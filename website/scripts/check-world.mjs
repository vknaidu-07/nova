import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import ts from 'typescript';
const compiled=ts.transpileModule(readFileSync('src/world-path.ts','utf8'),{compilerOptions:{target:ts.ScriptTarget.ES2022,module:ts.ModuleKind.ESNext}}).outputText;
const {sampleJourney}=await import('data:text/javascript;base64,'+Buffer.from(compiled).toString('base64'));
for(const distance of [8.4,13,19])for(let i=0;i<=1000;i++){
 const result=sampleJourney(i/1000,distance);assert.ok([...result.camera,...result.target].every(Number.isFinite));
 assert.ok(result.camera[2]>2,'Camera stays in front of the modeled displays');
 assert.deepEqual(result,sampleJourney(i/1000,distance),'Sampling/reverse traversal is deterministic');
}
for(let i=1;i<5;i++){
 const t=i/5,e=1e-5,a=sampleJourney(t-e,13),b=sampleJourney(t,13),c=sampleJourney(t+e,13);
 for(const field of ['camera','target'])for(let j=0;j<3;j++)assert.ok(Math.abs((b[field][j]-a[field][j])/e-(c[field][j]-b[field][j])/e)<.08,'Shared tangent at chapter transition');
}
assert.deepEqual(sampleJourney(-2,13),sampleJourney(0,13));assert.deepEqual(sampleJourney(3,13),sampleJourney(1,13));
console.log('PASS 3003 camera samples, deterministic reversal, continuous chapter tangents and clamped endpoints');
