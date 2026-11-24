"""Pinned TLS / production receiver benchmark. No USB input transport or OS injection.

Run after scripts/env.ps1; install matching app + test APKs first.
The baseline folder must contain the pre-optimization Nova.InputBench publish.
"""
import argparse,json,pathlib,subprocess,time

p=argparse.ArgumentParser()
p.add_argument('--server',required=True,help='Nova.InputBench.dll path (baseline or candidate)')
p.add_argument('--host',required=True,help='Laptop Wi-Fi address')
p.add_argument('--device',required=True)
p.add_argument('--label',default='wifi')
p.add_argument('--count',default='200')
p.add_argument('--no-delay',choices=['0','1'],default='0')
p.add_argument('--encoding',choices=['original','direct'],default='original')
p.add_argument('--port',default='47778')
p.add_argument('--load',default='0',help='Bounded CPU spin-worker count in the sink process')
p.add_argument('--stream',action='store_true',help='Stream 90 Hz moves; acknowledge periodically instead of per move')
p.add_argument('--out',default='artifacts/input-performance')
args=p.parse_args()
out=pathlib.Path(args.out);out.mkdir(parents=True,exist_ok=True)
invite=out/(args.label+'-invitation.local.json')
host_log=(out/(args.label+'-host.txt')).open('w')
server=subprocess.Popen(['dotnet',str(pathlib.Path(args.server).resolve()),'serve','ip='+args.host,'port='+args.port,'seconds=180','load='+args.load,'invite='+str(invite),'out='+str(out/(args.label+'-host.json'))],stdout=host_log,stderr=subprocess.STDOUT)
try:
    for _ in range(100):
        if invite.exists():break
        if server.poll() is not None:raise RuntimeError('Benchmark sink exited; inspect host log')
        time.sleep(.1)
    config=json.loads(invite.read_text())
    adb=['adb','-s',args.device]
    result=subprocess.run(adb+['shell','am','instrument','-w','-e','class','io.nova.controller.InputPerformanceTest#wifiProductionPipelineBenchmark',
        '-e','novaEncoding',args.encoding,'-e','novaNoDelay',args.no_delay,'-e','novaCount',args.count,
        '-e','novaStream','1' if args.stream else '0',
        '-e','novaHost',config['host'],'-e','novaPin',config['pin'],'-e','novaCode',config['code'],
        'io.nova.controller.test/androidx.test.runner.AndroidJUnitRunner'],capture_output=True,text=True,timeout=170)
    (out/(args.label+'-instrumentation.txt')).write_text(result.stdout+result.stderr)
    if 'OK (1 test)' not in result.stdout:raise RuntimeError('Benchmark failed; inspect instrumentation log')
    raw=subprocess.check_output(adb+['exec-out','run-as','io.nova.controller','cat','files/input-perf-wifi.json'])
    report=json.loads(raw);report.update(label=args.label,noDelay=args.no_delay,encoding=args.encoding)
    (out/(args.label+'.json')).write_text(json.dumps(report,indent=2))
    time.sleep(1.2) # Allow the sink's final count snapshot to include the barrier.
    host_snapshot=out/(args.label+'-host.json')
    if args.stream and host_snapshot.exists():
        host_report=json.loads(host_snapshot.read_text())
        if host_report['Moves']!=int(args.count) or host_report['held']!=0 or host_report['Presses']!=1 or host_report['Releases']!=1:raise RuntimeError('Streaming count/state mismatch')
    print(json.dumps({'label':args.label,'rttMs':report['rttMs'],'enqueueUs':report['enqueueUs']},indent=2),flush=True)
finally:
    # Terminate only this owned sink subprocess; it has no Windows input backend.
    server.terminate();server.wait(timeout=10);host_log.close()
    if invite.exists():invite.unlink()
