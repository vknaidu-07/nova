"""Synthetic arithmetic experiments, not human latency or hardware measurements."""
import json,math,pathlib
traces={
 'micro':[(.125,0.,8.)]*200,
 'slow':[(.4,.2,10.)]*200,
 'fast':[(8.,3.,8.)]*200,
 'reversals':[(2. if (i//10)%2==0 else -2.,0.,8.) for i in range(200)],
 'circle':[(40*(math.cos((i+1)*math.tau/200)-math.cos(i*math.tau/200)),40*(math.sin((i+1)*math.tau/200)-math.sin(i*math.tau/200)),8.) for i in range(200)],
 'stop':[(2.,0.,8.)]*100+[(0.,0.,8.)]*100,
}
results=[]
for name,trace in traces.items():
 for model in ['per_event_round','fractional_linear','adaptive_exploratory','ema_0.35','predict_8ms']:
  rem=[0.,0.];actual=[0.,0.];ideal=[0.,0.];filtered=[0.,0.];previous_lead=[0.,0.];max_error=0.;after_stop=0
  for i,(dx,dy,dt) in enumerate(trace):
   raw=[dx*1.5,dy*1.5];out=raw[:]
   if model=='adaptive_exploratory':out=[v*(1+min(math.hypot(dx,dy)/(dt/1000)/1000,1)) for v in raw]
   if model=='ema_0.35':
    filtered=[.35*v+.65*old for v,old in zip(raw,filtered)];out=filtered[:]
   if model=='predict_8ms':
    lead=[v*8/dt for v in raw];out=[v+a-b for v,a,b in zip(raw,lead,previous_lead)];previous_lead=lead
   emitted=[]
   for axis in range(2):
    ideal[axis]+=raw[axis]
    if model=='per_event_round':q=math.floor(out[axis]+.5)
    else:rem[axis]+=out[axis];q=math.trunc(rem[axis]);rem[axis]-=q
    actual[axis]+=q;emitted.append(q)
   max_error=max(max_error,math.dist(actual,ideal))
   if name=='stop' and i>=100 and any(emitted):after_stop+=1
  results.append(dict(trace=name,model=model,final_error_units=math.dist(actual,ideal),max_position_error_units=max_error,moving_samples_after_stop=after_stop))
path=pathlib.Path('artifacts/input-performance/pointer-models.json');path.parent.mkdir(parents=True,exist_ok=True)
path.write_text(json.dumps(dict(kind='synthetic model tradeoffs; adaptive intentionally changes gain; no human preference claim',results=results),indent=2))
print('Wrote',path,'with',len(results),'trace/model comparisons')
