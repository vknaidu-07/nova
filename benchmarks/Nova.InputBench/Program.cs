using System.Diagnostics;
using System.Net.WebSockets;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using Nova.Core;
using Nova.Host;

// Benchmarks never inject OS input. The live mode uses the production TLS host,
// validation, sequencing and arm gate with a recording backend on a separate port.
var mode=args.FirstOrDefault()??"micro";
string Option(string name,string fallback)=>args.FirstOrDefault(x=>x.StartsWith(name+"="))?[(name.Length+1)..]??fallback;
var output=Option("out","artifacts/input-performance/micro.json");
Directory.CreateDirectory(Path.GetDirectoryName(Path.GetFullPath(output))!);
if(mode=="probes") {await TransportProbes.Run(Option("invite",".local/input-probes.json"),int.Parse(Option("seconds","120")));return;}
if(mode=="serve") {
    var backend=new Sink();var engine=new InputEngine(backend);
    await using var host=new ControllerHost(engine,_=>Task.FromResult(true),_=>{});
    await host.StartAsync(int.Parse(Option("port","47778")));
    var code=host.Pairing.Open(DateTimeOffset.UtcNow);
    var invite=new {host=Option("ip","127.0.0.1")+":"+Option("port","47778"),pin=host.Fingerprint,code};
    File.WriteAllText(Option("invite",".local/input-bench-invite.json"),JsonSerializer.Serialize(invite));
    Console.WriteLine("BENCH_READY: sink backend, no OS input");
    var process=Process.GetCurrentProcess();var cpu=process.TotalProcessorTime;var wall=Stopwatch.StartNew();var allocated=GC.GetTotalAllocatedBytes(true);
    using var stop=new CancellationTokenSource(TimeSpan.FromSeconds(int.Parse(Option("seconds","240"))));
    var workers=Enumerable.Range(0,int.Parse(Option("load","0"))).Select(_=>new Thread(()=>{while(!stop.IsCancellationRequested)Thread.SpinWait(20000);}){IsBackground=true}).ToArray();
    foreach(var worker in workers)worker.Start();
    long lastSnapshot=0;
    try {while(!stop.IsCancellationRequested){
        if(host.Connected&&!engine.Armed)host.Arm(true);
        if(wall.ElapsedMilliseconds-lastSnapshot>=1000){lastSnapshot=wall.ElapsedMilliseconds;process.Refresh();
            File.WriteAllText(output,JsonSerializer.Serialize(new {backend.Moves,backend.Presses,backend.Releases,elapsedSeconds=wall.Elapsed.TotalSeconds,loadWorkers=workers.Length,cpuMs=(process.TotalProcessorTime-cpu).TotalMilliseconds,allocatedBytes=GC.GetTotalAllocatedBytes(false)-allocated,workingSetBytes=process.WorkingSet64,held=engine.HeldCount}));
        }
        await Task.Delay(5,stop.Token);
    }}catch(OperationCanceledException){}
    foreach(var worker in workers)worker.Join(1000);
    var report=new {kind="production_host_sink",wallSeconds=wall.Elapsed.TotalSeconds,cpuMs=(process.TotalProcessorTime-cpu).TotalMilliseconds,allocatedBytes=GC.GetTotalAllocatedBytes(true)-allocated,workingSetBytes=process.WorkingSet64,backend.Moves,backend.Presses,backend.Releases,arrivalIntervalsMs=Stats(backend.Intervals.ToArray())};
    File.WriteAllText(output,JsonSerializer.Serialize(report,new JsonSerializerOptions{WriteIndented=true}));
    Console.WriteLine(JsonSerializer.Serialize(report));return;
}
var bytes=Encoding.UTF8.GetBytes("{\"v\":1,\"seq\":1,\"session\":\"0123456789abcdef0123456789abcdef\",\"type\":\"move\",\"dx\":3,\"dy\":-2}");
var results=new List<object>();
if(OperatingSystem.IsWindows()) {
    results.Add(Measure("sendinput_zero_count_array_marshalling_only",NativeDispatchProbe.ArrayCall,50000));
    results.Add(Measure("sendinput_zero_count_in_marshalling_only",NativeDispatchProbe.ReferenceCall,50000));
}
results.Add(Measure("protocol_parse_byte_array",()=>Protocol.Parse(bytes),50000));
results.Add(Measure("protocol_parse_span",()=>Protocol.Parse(bytes.AsSpan()),50000));
var sample=new InputMessage(1,1,"move","0123456789abcdef0123456789abcdef",Dx:3,Dy:-2);
results.Add(Measure("json_serialize_message",()=>JsonSerializer.SerializeToUtf8Bytes(sample),50000));
if(mode=="loopback") {
    var backend=new Sink();var engine=new InputEngine(backend);
    await using var host=new ControllerHost(engine,_=>Task.FromResult(true),_=>{});await host.StartAsync(0,true);
    using var ws=new ClientWebSocket();ws.Options.RemoteCertificateValidationCallback=(_,cert,_,_)=>cert!=null&&cert.GetCertHashString(HashAlgorithmName.SHA256)==host.Fingerprint;
    using var deadline=new CancellationTokenSource(TimeSpan.FromMinutes(2));
    await ws.ConnectAsync(new Uri(host.Address.Replace("https:","wss:")+"/controller"),deadline.Token);
    async Task Send(object message)=>await ws.SendAsync(JsonSerializer.SerializeToUtf8Bytes(message),WebSocketMessageType.Text,true,deadline.Token);
    await Send(new {v=1,type="pair",name="NOVA benchmark sink",code=host.Pairing.Open(DateTimeOffset.UtcNow)});
    using var welcome=JsonDocument.Parse(await ControllerHost.Receive(ws,deadline.Token));var session=welcome.RootElement.GetProperty("session").GetString()!;
    host.Arm(true);long seq=0;var timings=new double[1000];var cpu=Process.GetCurrentProcess().TotalProcessorTime;var allocated=GC.GetTotalAllocatedBytes(true);var watch=Stopwatch.StartNew();
    for(var i=-100;i<timings.Length;i++) {
        var start=Stopwatch.GetTimestamp();await Send(new {v=1,seq=++seq,type="move",session,dx=1,dy=-1});await Send(new {v=1,seq=++seq,type="heartbeat",session});
        var pong=await ControllerHost.Receive(ws,deadline.Token);if(i>=0)timings[i]=Stopwatch.GetElapsedTime(start).TotalMilliseconds;
        await Task.Delay(4,deadline.Token);
    }
    results.Add(new {name="tls_loopback_move_then_barrier_rtt",latencyMs=Stats(timings),cpuMs=(Process.GetCurrentProcess().TotalProcessorTime-cpu).TotalMilliseconds,allocatedBytes=GC.GetTotalAllocatedBytes(true)-allocated,wallSeconds=watch.Elapsed.TotalSeconds,backend.Moves});
    ws.Abort();
}
File.WriteAllText(output,JsonSerializer.Serialize(new {kind=mode,utc=DateTimeOffset.UtcNow,results},new JsonSerializerOptions{WriteIndented=true}));
Console.WriteLine(File.ReadAllText(output));

static object Measure<T>(string name,Func<T> operation,int count) {
    for(var i=0;i<5000;i++)_ = operation();
    var durations=new double[count];var before=GC.GetAllocatedBytesForCurrentThread();var start=Stopwatch.GetTimestamp();
    for(var i=0;i<count;i++){var t=Stopwatch.GetTimestamp();_ = operation();durations[i]=Stopwatch.GetElapsedTime(t).TotalMilliseconds*1000;}
    return new {name,count,latencyUs=Stats(durations),allocatedBytesPerOperation=(GC.GetAllocatedBytesForCurrentThread()-before)/(double)count,operationsPerSecond=count/Stopwatch.GetElapsedTime(start).TotalSeconds};
}
static object Stats(double[] values) {
    if(values.Length==0)return new {count=0};Array.Sort(values);
    double P(double q)=>values[(int)Math.Clamp(Math.Ceiling(values.Length*q)-1,0,values.Length-1)];
    var mean=values.Average();
    return new {count=values.Length,p50=P(.5),p95=P(.95),p99=P(.99),max=values[^1],mean,jitterStdDev=Math.Sqrt(values.Average(x=>Math.Pow(x-mean,2)))};
}
sealed class Sink:IInputBackend {
    public long Moves,Presses,Releases;
    public readonly List<double> Intervals=[];
    private long last;
    public void Set(string action,bool down){if(down)Interlocked.Increment(ref Presses);else Interlocked.Increment(ref Releases);}
    public void Move(int dx,int dy){var now=Stopwatch.GetTimestamp();if(last!=0)Intervals.Add(Stopwatch.GetElapsedTime(last,now).TotalMilliseconds);last=now;Interlocked.Increment(ref Moves);}
    public void Scroll(int amount){}
}
