"""Isolated pinned-TLS / AES-GCM UDP echo probes. No production input listener."""
import argparse,json,pathlib,subprocess,time,uuid

p=argparse.ArgumentParser()
p.add_argument('--server',required=True);p.add_argument('--host',required=True);p.add_argument('--device',required=True)
args=p.parse_args();out=pathlib.Path('artifacts/input-performance');out.mkdir(parents=True,exist_ok=True)
invite=out/('probe-'+uuid.uuid4().hex+'.local.json')
with (out/'transport-probes-final-host.txt').open('w') as log:
    server=subprocess.Popen(['dotnet',str(pathlib.Path(args.server).resolve()),'probes','seconds=120','invite='+str(invite)],stdout=log,stderr=subprocess.STDOUT)
    try:
        for _ in range(100):
            if invite.exists():break
            if server.poll() is not None:raise RuntimeError('Probe server exited')
            time.sleep(.1)
        config=json.loads(invite.read_text());adb=['adb','-s',args.device]
        run=subprocess.run(adb+['shell','am','instrument','-w','-e','class','io.nova.controller.InputPerformanceTest#isolatedTransportFloorProbes',
            '-e','novaProbeHost',args.host,'-e','novaProbePin',config['pin'],'-e','novaUdpKey',config['udpKey'],
            'io.nova.controller.test/androidx.test.runner.AndroidJUnitRunner'],capture_output=True,text=True,timeout=100)
        (out/'transport-probes-final-run.txt').write_text(run.stdout+run.stderr)
        if 'OK (1 test)' not in run.stdout:raise RuntimeError('Probe failed; inspect log')
        data=json.loads(subprocess.check_output(adb+['exec-out','run-as','io.nova.controller','cat','files/input-perf-transport-probes.json']))
        if data['aes_gcm_udp_rttMs'] is None:raise RuntimeError('No valid UDP results; not a successful UDP measurement')
        (out/'transport-probes-final.json').write_text(json.dumps(data,indent=2));print(json.dumps(data,indent=2),flush=True)
    finally:
        server.terminate();server.wait(timeout=10)
        if invite.exists():invite.unlink()
