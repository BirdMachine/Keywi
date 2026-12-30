(function(root,factory){
  const api=factory();
  if(typeof module==="object"&&module.exports)module.exports=api;
  else root.FlightLab=api;
})(typeof globalThis!=="undefined"?globalThis:this,function(){
"use strict";
const ARROWS=["↖","↑","↗","←","◇","→","↙","↓","↘"];
const SCREEN=[[-1,-1],[0,-1],[1,-1],[-1,0],[0,0],[1,0],[-1,1],[0,1],[1,1]];
// Map screen directions to the two axes of an isometric 6x6 tile board.
const ISO=[[ -1,0],[-1,-1],[0,-1],[-1,1],[0,0],[1,-1],[0,1],[1,1],[1,0]];
const clamp=(v,lo,hi)=>Math.max(lo,Math.min(hi,v));
const len=(x,y)=>Math.hypot(x,y);
function direction(dx,dy) {
  if(!dx&&!dy)return 4;
  const a=Math.atan2(dy,dx), oct=Math.round(a/(Math.PI/4));
  return [5,8,7,6,3,0,1,2][((oct%8)+8)%8];
}
function classify(dx,dy,threshold,startIndex){
  return len(dx,dy)<threshold?{kind:"tap",index:startIndex}:{kind:"swipe",index:direction(dx,dy),dx,dy};
}
const academyGoals=[[3,2],[4,4],[2,4],[1,2],[4,1]];
const flickBeacons=[[250,63],[277,160],[184,203],[74,173],[83,52],[175,42],[265,190],[144,120]];
const sectorGoals=[[48,48],[184,49],[295,90],[278,204],[160,195],[40,160],[295,45],[52,201]];
const rhythmCues=[1,5,8,3,0,7,2,6,4,1,8,5];
function create(mode,now=0){
  let state={mode,score:0,chain:0,round:0,attempts:0,feedback:"Ready when you are.",tone:"neutral",done:false,stamp:now};
  if(mode==="course")Object.assign(state,{x:2,y:2,goals:academyGoals.map(p=>p.slice())});
  if(mode==="flick")Object.assign(state,{aim:[160,120],targets:flickBeacons.map(p=>p.slice())});
  if(mode==="sector")Object.assign(state,{aim:[160,120],targets:sectorGoals.map(p=>p.slice())});
  if(mode==="rhythm")Object.assign(state,{cues:rhythmCues.slice(),beatStart:now,endBeat:now+1600,started:false});
  return state;
}
function withFeedback(s,text,tone,now){return {...s,feedback:text,tone,stamp:now};}
function confirmTarget(s,now,radius,points,label){
  const t=s.targets[s.round];
  const error=len(s.aim[0]-t[0],s.aim[1]-t[1]);
  if(error>radius)return withFeedback({...s,attempts:s.attempts+1,chain:0},"Outside the ring · "+Math.round(error)+" px off. Fine-tune and retry.","warm",now);
  const next=s.round+1;
  return withFeedback({...s,attempts:s.attempts+1,round:next,score:s.score+points+10*s.chain,chain:s.chain+1,done:next>=s.targets.length},
    "✓ "+label+" · "+Math.round(error)+" px off"+(next>=s.targets.length?" · Course cleared!":""),"good",now);
}
function apply(s,e,now=0,cfg={}){
  if(s.done)return s;
  const i=e.index;
  if(!Number.isInteger(i)||i<0||i>8)return s;
  if(s.mode==="course"){
    if(e.kind!=="tap")return withFeedback(s,"This course uses snap taps, not swipes.","warm",now);
    if(i===4){
      const [gx,gy]=s.goals[s.round],good=s.x===gx&&s.y===gy;
      if(!good)return withFeedback({...s,attempts:s.attempts+1,chain:0},"Not over the lantern yet. Snap to its tile.","warm",now);
      const next=s.round+1;
      return withFeedback({...s,round:next,score:s.score+100+10*s.chain,chain:s.chain+1,attempts:s.attempts+1,done:next>=s.goals.length},
        "✓ Lantern collected"+(next>=s.goals.length?" · Academy route complete!":""),"good",now);
    }
    const [dx,dy]=ISO[i], x=clamp(s.x+dx,0,5),y=clamp(s.y+dy,0,5);
    return withFeedback({...s,x,y,attempts:s.attempts+1},x===s.x&&y===s.y?"Edge of training garden. Try another direction.":"Snap "+ARROWS[i]+" · tile "+(x+1)+", "+(y+1),"neutral",now);
  }
  if(s.mode==="flick"){
    if(e.kind==="tap"&&i===4)return confirmTarget(s,now,16,100,"Beacon photographed");
    if(e.kind!=="swipe")return withFeedback(s,"Swipe the frame to flick the camera reticle. Center confirms.","warm",now);
    const [vx,vy]=SCREEN[i], scale=Math.max(30,Math.min(160,len(e.dx,e.dy)*(cfg.flickGain||1.8)));
    const norm=len(vx,vy)||1;
    const x=clamp(s.aim[0]+vx/norm*scale,10,310),y=clamp(s.aim[1]+vy/norm*scale,10,230);
    const [tx,ty]=s.targets[s.round], dist=len(tx-s.aim[0],ty-s.aim[1]), projected=len(tx-x,ty-y);
    // Deliberate generous snap only when angle agrees and stroke reaches the beacon.
    const aligned=(dist>0)&&(direction(tx-s.aim[0],ty-s.aim[1])===i);
    const snap=aligned&&projected<=Math.max(32,scale*.45);
    return withFeedback({...s,aim:snap?[tx,ty]:[x,y],attempts:s.attempts+1},snap?"✓ Snapped to beacon · tap ◇ to log it.":"Flick "+ARROWS[i]+" · "+Math.round(len(tx-x,ty-y))+" px away",snap?"good":"neutral",now);
  }
  if(s.mode==="sector"){
    if(e.kind==="tap"){
      if(i===4)return confirmTarget(s,now,10,120,"Calibration accepted");
      const [vx,vy]=SCREEN[i];
      return withFeedback({...s,aim:[160+vx*96,120+vy*72],attempts:s.attempts+1},"Sector "+ARROWS[i]+" selected · swipe to fine-tune.","neutral",now);
    }
    const gain=cfg.fineGain||.35, x=clamp(s.aim[0]+e.dx*gain,10,310), y=clamp(s.aim[1]+e.dy*gain,10,230);
    const [tx,ty]=s.targets[s.round],error=len(tx-x,ty-y);
    return withFeedback({...s,aim:[x,y],attempts:s.attempts+1},"Fine adjustment · "+Math.round(error)+" px off"+(error<=10?" · confirm ◇":""),error<=10?"good":"neutral",now);
  }
  if(s.mode==="rhythm"){
    if(!s.started)return withFeedback(s,"Press Start beats first.","neutral",now);
    if(e.kind!=="tap")return withFeedback(s,"Beat challenge uses taps.","warm",now);
    const target=s.cues[s.round],error=Math.abs(now-s.endBeat);
    const early=now<s.endBeat-330;
    if(early)return withFeedback({...s,attempts:s.attempts+1},"A little early · wait for the gold pulse.","warm",now);
    const accurate=(i===target&&error<=330);
    const perfect=accurate&&error<=140;
    let next=s.round+1;
    return withFeedback({...s,attempts:s.attempts+1,round:next,score:s.score+(perfect?100:accurate?60:0),chain:accurate?s.chain+1:0,beatStart:now,endBeat:now+1600,done:next>=s.cues.length},
      perfect?"PERFECT ✦":accurate?"GOOD · "+Math.round(error)+" ms":"Try the next cue",accurate?"good":"warm",now);
  }
  return s;
}
function startBeat(s,now){return {...s,started:true,beatStart:now,endBeat:now+1600,feedback:"Follow the visual ring.",stamp:now}}
function tick(s,now){
  if(s.mode!=="rhythm"||!s.started||s.done||now<s.endBeat+330)return s;
  let next=s.round+1;return withFeedback({...s,round:next,chain:0,beatStart:now,endBeat:now+1600,done:next>=s.cues.length},"Missed cue · next one is ready.","warm",now);
}
return {ARROWS,SCREEN,ISO,direction,classify,create,apply,startBeat,tick};
});