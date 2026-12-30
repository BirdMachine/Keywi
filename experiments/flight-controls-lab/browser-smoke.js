"use strict";
const assert=require("node:assert/strict");
const {pathToFileURL}=require("node:url");
const path=require("node:path");
const {chromium}=require(process.env.PLAYWRIGHT_CORE||"playwright-core");
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.CHROME_PATH||"/usr/bin/google-chrome",headless:true,args:["--no-sandbox"]});
 try{
  const page=await browser.newPage({viewport:{width:390,height:844},hasTouch:true,isMobile:true});
  const errors=[];page.on("pageerror",e=>errors.push(String(e)));
  await page.goto(pathToFileURL(path.resolve(__dirname,"assets/index.html")).href);
  const state=()=>page.evaluate(()=>window.flightLabDebug.getState());
  const key=i=>page.locator('[data-key="'+i+'"]');
  await key(8).tap(); await key(4).tap();
  assert.equal((await state()).round,1);assert.equal((await state()).score,100);
  console.log("PASS browser taps: academy");
  await page.getByRole("tab",{name:"02 · Flick"}).click();
  const box=await key(4).boundingBox();const cx=box.x+box.width/2,cy=box.y+box.height/2;
  await page.mouse.move(cx,cy);await page.mouse.down();await page.mouse.move(cx+70,cy-45,{steps:5});await page.mouse.up();
  assert.deepEqual((await state()).aim,[250,63]);await key(4).tap();assert.equal((await state()).round,1);
  console.log("PASS browser pointer swipe: flick and confirm");
  await page.getByRole("tab",{name:"03 · Calibrate"}).click();await key(0).tap();
  const b=await key(4).boundingBox(),x=b.x+b.width/2,y=b.y+b.height/2;
  await page.mouse.move(x,y);await page.mouse.down();await page.mouse.move(x-46,y,{steps:4});await page.mouse.up();
  await key(4).tap();assert.equal((await state()).round,1);
  console.log("PASS browser coarse and fine adjustment");
  await page.getByRole("tab",{name:"04 · Pulse"}).click();await page.getByRole("button",{name:"Start visual beats"}).click();
  await page.waitForFunction(()=>document.querySelector('[data-key="1"]').classList.contains("beat"),{},{timeout:4000});
  await key(1).tap();assert.equal((await state()).round,1);assert.ok((await state()).score>0);
  console.log("PASS browser visual beat");
  await page.locator("summary").click();await page.locator("#cut").selectOption("square");
  assert.ok(await key(0).evaluate(e=>e.classList.contains("alt")));
  assert.deepEqual(errors,[]);
  console.log("PASS frame config and no page errors");
  await page.screenshot({path:path.resolve(__dirname,"build","control-lab-browser.png"),fullPage:true});
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exit(1)});
