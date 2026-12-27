// Run with node tests/slider_orientation.js. Exercise the editor's grid math without a browser.
const assert = require("node:assert/strict");
const fs = require("node:fs");
const vm = require("node:vm");
const source = fs.readFileSync(require.resolve("../editor.js"), "utf8");
const tiles = [];
let edits = 0, warnings = 0;
const context = vm.createContext({
  page: () => ({tiles}), tile: () => tiles[0], selected: 0,
  edit: fn => { edits++; fn(); }, message: () => warnings++
});
vm.runInContext(source.slice(source.indexOf("const COLS="),source.indexOf("function positionBox")),context);
for (const action of ["PC volume","PC brightness","Playback slider"]) {
  tiles.length = 0;
  tiles.push({action,x:7,y:0,w:1,h:3,rotation:90,color:"Blue"});
  const t = tiles[0];
  context.orientSlider(true);
  assert.deepEqual([t.x,t.y,t.w,t.h,t.rotation,t.color],[5,0,3,1,0,"Blue"]);
  context.orientSlider(false);
  assert.deepEqual([t.x,t.y,t.w,t.h],[5,0,1,3]);
  tiles.push({x:0,y:0,w:5,h:4},{x:6,y:0,w:2,h:4});
  context.orientSlider(true);
  assert.equal(t.w,1);
  tiles.length = 1;
  t.action = "Media";
  context.orientSlider(true);
  assert.equal(t.w,1);
}
assert.equal(edits,6);
assert.equal(warnings,3);
