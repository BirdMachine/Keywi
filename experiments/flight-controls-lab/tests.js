"use strict";
const assert=require("node:assert/strict"),L=require("./engine.js");
let checks=0;
function check(label,fn){fn();checks++;console.log("PASS",label)}
function tap(s,i,now=0){return L.apply(s,{kind:"tap",index:i},now)}
function swipe(s,dx,dy){return L.apply(s,L.classify(dx,dy,18,4),0,{fineGain:.35,flickGain:1.8})}
check("quantize all eight screen directions",()=>{
 const vectors=[[-1,-1],[0,-1],[1,-1],[-1,0],[0,0],[1,0],[-1,1],[0,1],[1,1]];
 vectors.forEach(([x,y],i)=>assert.equal(L.direction(x,y),i));
});
check("short motion is tap, long motion is swipe",()=>{
 assert.deepEqual(L.classify(4,4,18,3),{kind:"tap",index:3});
 assert.deepEqual(L.classify(30,4,18,4),{kind:"swipe",index:5,dx:30,dy:4});
});
check("academy requires correct center confirmation",()=>{
 let s=L.create("course");
 s=tap(s,4);assert.equal(s.round,0);assert.equal(s.score,0);
 s=tap(s,8);assert.equal(s.x,3);assert.equal(s.y,2);
 s=tap(s,4);assert.equal(s.round,1);assert.equal(s.score,100);
});
check("academy entire course is reachable and completes",()=>{
 let s=L.create("course");
 while(!s.done){
  const goal=s.goals[s.round], todo=[[s.x,s.y,[]]], seen=new Set();
  let path;
  while(todo.length){
   const [x,y,p]=todo.shift(),k=x+","+y;if(seen.has(k))continue;seen.add(k);
   if(x===goal[0]&&y===goal[1]){path=p;break}
   L.ISO.forEach(([dx,dy],i)=>{if(i!==4){let nx=Math.max(0,Math.min(5,x+dx)),ny=Math.max(0,Math.min(5,y+dy));todo.push([nx,ny,[...p,i]])}});
  }
  assert.ok(path);path.forEach(i=>s=tap(s,i));s=tap(s,4);
 }
 assert.equal(s.round,5);assert.equal(s.score,600);assert.equal(s.chain,5);
});
check("flick snaps camera reticle without auto-confirm",()=>{
 let s=L.create("flick");s=swipe(s,70,-45);
 assert.deepEqual(s.aim,s.targets[0]);assert.equal(s.round,0);
 s=tap(s,4);assert.equal(s.round,1);assert.equal(s.score,100);
});
check("sector coarse tap then fine swipe then center confirm",()=>{
 let s=L.create("sector");s=tap(s,0);assert.deepEqual(s.aim,[64,48]);
 s=tap(s,4);assert.equal(s.round,0);
 s=swipe(s,-46,0);assert.ok(Math.abs(s.aim[0]-48)<1);
 s=tap(s,4);assert.equal(s.round,1);assert.equal(s.score,120);
});
check("rhythm start, early, perfect, missed cue",()=>{
 let s=L.create("rhythm");s=L.startBeat(s,0);s=tap(s,1,200);assert.equal(s.round,0);
 s=tap(s,1,1600);assert.equal(s.round,1);assert.equal(s.score,100);
 s=L.tick(s,s.endBeat+331);assert.equal(s.round,2);assert.equal(s.chain,0);
});
check("all states isolated across mode changes",()=>{
 let s=tap(L.create("course"),8);assert.notEqual(s.x,2);
 const f=L.create("flick");assert.equal(f.score,0);assert.deepEqual(f.aim,[160,120]);assert.equal(f.mode,"flick");
});
console.log(checks+" engine tests passed");
