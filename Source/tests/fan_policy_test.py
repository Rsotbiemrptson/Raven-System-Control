"""Host-only integration tests. All device paths/commands use temporary fixtures."""
from pathlib import Path
import os, subprocess, tempfile, time, shutil, signal

source=Path(__file__).resolve().parents[1]/'assets/hardware.sh'
with tempfile.TemporaryDirectory(prefix='odin-controls-test-') as folder:
    root=Path(folder);bin=root/'bin';bin.mkdir();state=root/'settings';state.mkdir()
    fan=root/'fan';fan.mkdir();(fan/'state').write_text('1');(fan/'duty').write_text('25000');(fan/'period').write_text('50000')
    thermal=root/'thermal/thermal_zone0';thermal.mkdir(parents=True);(thermal/'temp').write_text('49000')
    uptime=root/'uptime';uptime.write_text('100.00 0.00')
    lights=root/'lights';lights.mkdir();(lights/'left').touch();(lights/'right').touch()
    for side,name in [('l','left'),('r','right')]:
        (lights/side).mkdir();(lights/side/'enable').write_text('1');(lights/side/'brightness').symlink_to('../'+name)
    replacements={
        'D=/data/local/odin-controls':f'D={root}/control',
        '/sys/class/gpio5_pwm2':str(fan), '/sys/class/thermal':str(root/'thermal'),
        '/sys/devices/virtual/thermal':str(root/'thermal'),
        '/sys/class/sn3112l/led/brightness':str(lights/'left'),
        '/sys/class/sn3112r/led/brightness':str(lights/'right'),
        '/sys/class/sn3112$controller/led':str(lights)+'/$controller',
        '/sys/class/sn3112l/led/enable':str(lights/'l/enable'),
        '/sys/class/sn3112r/led/enable':str(lights/'r/enable'),
        '/proc/uptime':str(uptime), 'sleep 3':'sleep 0.05',
    }
    script=source.read_text()
    for a,b in replacements.items():script=script.replace(a,b)
    writes=root/'zone-writes'
    settles=root/'observer-settles'
    script=script.replace('then sleep 1;fi', 'then echo settle >> "'+str(settles)+'";sleep 1;fi')
    script=script.replace('  echo "$2-$r:$g:$b:255" > "$1"', '  echo "$1|$2-$r:$g:$b:255" >> "'+str(writes)+'"; echo "$2-$r:$g:$b:255" > "$1"')
    helper=root/'hardware.sh';helper.write_text(script)
    def executable(name,body):
        p=bin/name;p.write_text('#!/bin/sh\n'+body+'\n');p.chmod(0o700)
    executable('id','echo 0')
    executable('am','echo 0')
    executable('getprop','case "$1" in ro.product.model) echo Odin3;; *) echo 35;; esac')
    executable('getenforce','echo Enforcing')
    executable('stat','echo 0') # Mocked root-owned session, even for an unprivileged host user.
    executable('settings',f'''D={state}
case "$3" in
get) if [ -f "$D/$5" ]; then cat "$D/$5";else echo null;fi;;
put) [ ! -f "$D/fail-$5-$6" ] || exit 1
 if [ "$5:$6" = smart_fan_mode_switch:1 ] && [ -f "$D/pause-cleanup" ]; then
  touch "$D/cleanup-entered"
  while [ -f "$D/pause-cleanup" ]; do sleep 0.01; done
 fi
 printf '%s' "$6" > "$D/$5"
 echo "$5=$6" >> "$D/put-log"
 if [ "$(getprop ro.product.model)" = Odin3 ]; then
  case "$5:$6" in
   fan_mode:0) echo 0 > "{fan}/state";;
   fan_mode:6) echo 1 > "{fan}/state";cat "$D/fan_speed" > "{fan}/duty";;
   fan_speed:*) printf '%s' "$6" > "{fan}/duty";;
  esac
 fi;;
delete) [ -f "$D/ignore-delete-$5" ] || rm -f "$D/$5";;
*) exit 1;;
esac''')
    env=dict(os.environ,PATH=str(bin)+':'+os.environ['PATH'])
    def run(*args,ok=True):
        # Stop may wait up to5s for the controller; allow its timeout response
        # to reach the harness rather than killing the caller at the same limit.
        p=subprocess.run(['sh',str(helper),*map(str,args)],env=env,capture_output=True,text=True,timeout=8)
        if ok:assert p.returncode==0 and p.stdout.startswith('OK'),(args,p.stdout,p.stderr)
        else:assert p.returncode!=0,(args,p.stdout,p.stderr)
        return p.stdout
    def value(key):return (state/key).read_text() if (state/key).exists() else 'null'
    def waitfor(predicate):
        deadline=time.monotonic()+4
        while time.monotonic()<deadline:
            if predicate():return
            time.sleep(.02)
        raise AssertionError('Timed out waiting for mocked hardware state')

    token='2'*32;control=root/'control';runpath=control/'run'
    (thermal/'type').write_text('cpu-test-a');(thermal/'temp').write_text('42000')
    def zone(n,kind,temp):
        p=root/('thermal/thermal_zone'+str(n));p.mkdir(exist_ok=True);(p/'type').write_text(kind);(p/'temp').write_text(str(temp));return p
    cpu2=zone(1,'cpu-test-b',62000);gpu=zone(2,'gpuss-0',55000);battery=zone(3,'battery',31000)
    def cfg(sensor='cpu-average',mode='off',rate=5,manual=70,kind='manual'):
        (root/'curve.cfg').write_text(f'{kind} {sensor} 45 50 75 50 70 {manual} 45:0,50:50,75:70 standard {mode} {rate}\n'.replace('\\n','\n'))
    def advance(t):
        uptime.write_text(f'{t}.00 0.00');run('lease',token)
    def pwm(v):return (fan/'duty').read_text().strip()==str(v*500)
    def begin(t=100,**options):
        uptime.write_text(f'{t}.00 0.00');(state/'fan_mode').write_text('5');(state/'smart_fan_mode_switch').write_text('0');(state/'fan_speed').write_text('30000');cfg(**options);run('start2',token);waitfor(lambda:(runpath/'status').exists())
    try:
        assert run('fan-temperature','cpu-average').strip()=='OK 52'
        assert run('fan-temperature','cpu-max').strip()=='OK 62'
        assert run('fan-temperature','gpu-max').strip()=='OK 55'
        assert run('fan-temperature','battery').strip()=='OK 31'
        assert run('fan-sensors').strip()=='OK cpu-average,cpu-max,gpu-max,battery'
        (battery/'temp').write_text('-40960');run('fan-temperature','battery',ok=False);assert 'battery' not in run('fan-sensors');(battery/'temp').write_text('31000')
        run('fan-temperature','skin',ok=False)
        print('PASS named sensor discovery, CPU average/hottest, GPU/battery, absent and invalid sensor handling')
        begin(mode='up',rate=1);waitfor(lambda:pwm(50));advance(104);waitfor(lambda:pwm(54));advance(107);waitfor(lambda:pwm(57))
        cfg(mode='up',rate=1,manual=50);run('update2',token);waitfor(lambda:pwm(50));run('stop')
        begin(t=200);waitfor(lambda:pwm(70));cfg(mode='down',rate=2,manual=50);run('update2',token);advance(204);waitfor(lambda:pwm(62));advance(210);waitfor(lambda:pwm(50))
        cfg(mode='down',rate=2,manual=70);run('update2',token);waitfor(lambda:pwm(70));run('stop')
        begin(t=300,mode='both',rate=2);waitfor(lambda:pwm(50));advance(304);waitfor(lambda:pwm(58));cfg(mode='both',rate=2,manual=50);run('update2',token);advance(306);waitfor(lambda:pwm(54));advance(309);waitfor(lambda:pwm(50));run('stop')
        print('PASS off/up/down/both ramps use elapsed time, enforce startup floor and honor immediate unrestricted directions')
        for mode,rate in [('bad',5),('off',0),('off',21)]:
            cfg(mode=mode,rate=rate);run('start2',token,ok=False);assert not runpath.exists()
        begin(t=400);waitfor(lambda:pwm(70));log_before=(state/'put-log').read_text();run('fan-screen','off');assert not runpath.exists();assert value('fan_mode')=='4' and value('smart_fan_mode_switch')=='1'
        delta=(state/'put-log').read_text()[len(log_before):];assert 'fan_mode=5' not in delta,'Sleep restored Sport before Smart'
        run('start2',token,ok=False);run('start',token,'manual',0,45,50,75,50,70,55,ok=False);assert not runpath.exists()
        run('fan-screen','on');assert not runpath.exists(),'Clearing the guard must not restart a loop by itself'
        print('PASS screen-off stops loop, hands directly to Smart, blocks starts and needs explicit awake reapplication')
        (cpu2/'temp').write_text('80000');begin_failed=False
        cfg(sensor='battery');uptime.write_text('500.00 0.00');run('start2',token);waitfor(lambda:not runpath.exists());assert value('fan_mode')=='4';assert (control/'last-result').read_text()=='temperature-fallback';(cpu2/'temp').write_text('62000')
        begin(t=600,sensor='gpu-max');waitfor(lambda:pwm(70));(gpu/'temp').write_text('invalid');waitfor(lambda:not runpath.exists());assert value('fan_mode')=='4';(gpu/'temp').write_text('55000')
        print('PASS non-CPU profiles retain independent CPU emergency guard; sensor loss returns to Smart')
    finally:
        try:run('stop')
        except Exception:pass
