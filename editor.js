"use strict";
const $ = id => document.getElementById(id);
const colors = {Dock:"#fa6b50", Mint:"#56d6ad", Blue:"#78acff", Coral:"#ff8276", Gold:"#ffc665"};
const sample = {Time:new Date().toLocaleTimeString([],{hour:"2-digit",minute:"2-digit",hour12:false}),Date:new Date().toLocaleDateString(undefined,{weekday:"short",day:"numeric",month:"short"}),CPU:"34%",RAM:"61%","Now playing":"Track title"};
let config, deck, saved, index = 0, selected = -1, drag;
let stagedMedia, mediaRequest;
const past = [], future = [];
const paths = {
  keyboard:"M2 5h20v14H2zM6 9h.1m3.9 0h.1m3.9 0h.1m3.9 0h.1M6 12h.1m3.9 0h.1m3.9 0h.1m3.9 0h.1M8 15h8",
  menu:"M3 6h18M3 12h18M3 18h18",left:"M15 6l-6 6 6 6",right:"M9 6l6 6-6 6",
  move:"M12 2v20M2 12h20M9 5l3-3 3 3M9 19l3 3 3-3M5 9l-3 3 3 3M19 9l3 3-3 3",
  saved:"M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0M7.5 12l3 3 6-6",
  Dock:"M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z",
  Grid:"M3 4h11v8H3z M18 4h3v8h-3z M3 16h5v4H3z M12 16h9v4h-9z",
  Lyrics:"M3 5h9M3 10h7M3 15h5M16 17V5l5 2M16 17a3 3 0 1 1-6 0a3 3 0 1 1 6 0",
  "Playback slider":"M8 5v14l11-7z",
  "PC volume":"M3 9h4l5-5v16l-5-5H3zM15 9q3 3 0 6M18 5q7 7 0 14",
  "PC brightness":"M17 12a5 5 0 1 1-10 0 5 5 0 1 1 10 0M12 1v3m0 16v3M1 12h3m16 0h3M4 4l2 2m12 12 2 2M4 20l2-2M18 6l2-2",
  Music:"M9 17V5l12-2v12M9 9l12-2M9 17a3 3 0 1 1-6 0 3 3 0 1 1 6 0M21 15a3 3 0 1 1-6 0 3 3 0 1 1 6 0",
  Clock:"M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0M12 6v6l4 2",
  Media:"M5 3h14q2 0 2 2v14q0 2-2 2H5q-2 0-2-2V5q0-2 2-2M3 17l5-5 4 4 4-5 5 5M11 8a1.5 1.5 0 1 1-3 0 1.5 1.5 0 0 1 3 0",
  Monitor:"M4 3h16q2 0 2 2v10q0 2-2 2H4q-2 0-2-2V5q0-2 2-2M12 17v4M8 21h8",
  Metrics:"M2 12h5l3-9 4 18 3-9h5",
  undo:"M9 5l-6 6 6 6M3 11h11q7 0 7 7",redo:"M15 5l6 6-6 6M21 11H10q-7 0-7 7",
  moon:"M20.8 14.1A9.4 9.4 0 0 1 9.9 3.2 9.4 9.4 0 1 0 20.8 14.1Z",
  sun:"M17 12a5 5 0 1 1-10 0 5 5 0 1 1 10 0M12 1v2m0 18v2M1 12h2m18 0h2M4 4l1.6 1.6m12.8 12.8L20 20M4 20l1.6-1.6M18.4 5.6L20 4",
  save:"M4 3h13l4 4v13a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1ZM8 3v6h8V3M7 21v-8h10v8",
  apps:"M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 17.5h7m-3.5-3.5v7",
  plus:"M5 12h14M12 5v14",close:"M6 6l12 12M18 6 6 18",up:"M12 20V4m-6 6 6-6 6 6",down:"M12 4v16m-6-6 6 6 6-6",
  upload:"M4 16v5h16v-5M12 16V3M6 9l6-6 6 6",download:"M4 16v5h16v-5M12 3v13M6 10l6 6 6-6",
  expand:"M3 9V3h6m6 0h6v6M3 15v6h6m6 0h6v-6",collapse:"M9 3v6H3m12-6v6h6M3 15h6v6m6 0v-6h6",
  refresh:"M20 10a8 8 0 0 0-14-4L3 9m0-6v6h6m-5 5a8 8 0 0 0 14 4l3-3m-6 0h6v6",
  reset:"M3 10a9 9 0 1 1 1 7M3 4v6h6",sliders:"M3 7h5m4 0h9M3 17h9m4 0h5M12 7a2 2 0 1 1-4 0 2 2 0 1 1 4 0m4 10a2 2 0 1 1-4 0 2 2 0 1 1 4 0",
  copy:"M8 8h13v13H8zM16 5V3H3v13h2",trash:"M3 6h18M9 6V3h6v3M6 6l1 15h10l1-15M10 10v7m4-7v7",
  phone:"M4 5h16q2 0 2 2v10q0 2-2 2H4q-2 0-2-2V7q0-2 2-2M5 11v2",
  hidden:"M3 3l18 18M10 5q7-1 12 7l-3 4M6 6l-4 6q5 9 14 6M10 10a3 3 0 0 0 4 4",
  grip:"M9 5v.2m6-.2v.2M9 12v.2m6-.2v.2M9 19v.2m6-.2v.2",
  Terminal:"M4 5l7 7-7 7M13 19h8","VS Code":"M3 7l3-2 10 9V4l5-2v20l-5-2V10L6 19l-3-2 13-13v16z",
  Browser:"M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0M2 12h20M12 2q-9 10 0 20 9-10 0-20",
  Files:"M2 6q0-2 2-2h5l3 3h8q2 0 2 2v9q0 2-2 2H4q-2 0-2-2ZM2 10h20",
  Spotify:"M3 8q9-4 18 1 M4 12q8-3 16 1 M6 16q6-2 12 1",
  Discord:"M7 18l-1 2-4-2q0-8 4-13l4-1 1 2h2l1-2 4 1q4 5 4 13l-4 2-1-2M6 16q6 3 12 0M9 11v2m6-2v2",
  Snip:"M9 7a3.5 3.5 0 1 1-7 0 3.5 3.5 0 1 1 7 0M9 17a3.5 3.5 0 1 1-7 0 3.5 3.5 0 1 1 7 0M8 9l13 11M8 15 21 4",
  Mute:"M3 9h4l5-5v16l-5-5H3zM16 9l6 6m0-6-6 6",
  "Screen Off":"M12 2v10M6 5a9 9 0 1 0 12 0",Lock:"M5 10h14v11H5zM8 10V7a4 4 0 0 1 8 0v3M12 14v3",
  Settings:"M10 2h4l1 3 2 1 3-.5 2 3.5-2 2v2l2 2-2 3.5-3-.5-2 1-1 3h-4l-1-3-2-1-3 .5L2 15l2-2v-2L2 9l2-3.5L7 6l2-1zM16 12a4 4 0 1 1-8 0 4 4 0 1 1 8 0",
  "Wi-Fi":"M2 8q10-9 20 0M5 12q7-6 14 0M8 16q4-3 8 0M12 20v.1",Bluetooth:"M5 6l14 11-7 5V2l7 5L5 18",
  Date:"M3 5h18v16H3zM3 10h18M8 3v4m8-4v4M8 15h2m4 0h2",
  CPU:"M5 5h14v14H5zM9 9h6v6H9zM9 2v3m6-3v3M9 19v3m6-3v3M2 9h3m-3 6h3m14-6h3m-3 6h3",
  RAM:"M2 6h20v11H2zM6 10v3m4-3v3m4-3v3m4-3v3M6 17v2m4-2v2m4-2v2m4-2v2",
  Previous:"M19 5v14L8 12zM5 5v14",Next:"M5 5v14l11-7zM19 5v14","Play / Pause":"M4 5v14l10-7zM18 5v14m4-14v14",
  info:"M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0M12 11v5m0-9v.2",
  check:"M4 13l5 5L20 6"
};
function automaticIcon(target) {
  if(!/^https?:\/\//i.test(target)) return "";
  try {
    let host=new URL(target).hostname.replace(/\.$/,"");
    while(host.includes(".")) {
      if(Object.hasOwn(config.siteIcons,host)) return config.siteIcons[host];
      host=host.slice(host.indexOf(".")+1);
    }
  } catch {}
  return "";
}
function shortcutIcon(name) {
  if(!config || !Object.hasOwn(config.added,name)) return deck?.shortcutIcons?.[name] || "";
  return Object.hasOwn(config.shortcutIcons,name) ? config.shortcutIcons[name] : automaticIcon(config.added[name]);
}
function icon(name,custom=true) {
  const keyName=custom && shortcutIcon(name);
  if(keyName) return navSymbol({type:"Dock",navIcon:keyName});
  const ns="http://www.w3.org/2000/svg";
  const svg=document.createElementNS(ns,"svg"), path=document.createElementNS(ns,"path");
  svg.setAttribute("viewBox","0 0 24 24");
  svg.setAttribute("aria-hidden","true");
  if(custom && /^https?:\/\//i.test(config?.added?.[name] || "")) name="Browser";
  name=name.replace(/^Open /,"");
  if(name.startsWith("Monitor: ")) name="Monitor";
  const key=({Stopwatch:"Clock",Alarm:"Clock",Pomodoro:"Clock","Media library":"Files","Task Manager":"Metrics",Time:"Clock","Now playing":"Music"})[name] || name;
  path.setAttribute("d",Object.hasOwn(paths,key) ? paths[key] : paths.Dock);
  svg.append(path);
  return svg;
}
document.querySelectorAll("[data-icon]").forEach(node=>node.prepend(icon(node.dataset.icon)));
function setTheme(theme) {
  const dark=theme==="dark";
  document.documentElement.dataset.theme=theme;
  $("theme").replaceChildren(icon(dark?"sun":"moon"));
  $("theme").title="Switch to "+(dark?"light":"dark")+" mode";
  $("theme").setAttribute("aria-label",$("theme").title);
  try { localStorage.setItem("zwei-theme",theme); } catch {}
}
let initialTheme="light";
try { initialTheme=localStorage.getItem("zwei-theme") || initialTheme; } catch {}
setTheme(initialTheme);
$("theme").onclick=()=>setTheme(document.documentElement.dataset.theme==="dark"?"light":"dark");

$("more").onclick=()=>{
  const open=$("more").getAttribute("aria-expanded")==="true";
  $("more").setAttribute("aria-expanded",String(!open));
};
$("help").onclick=()=>$("shortcuts").showModal();
$("closeHelp").onclick=()=>$("shortcuts").close();
$("retry").onclick=()=>location.reload();
// Only dismiss on a complete backdrop gesture, never on a drag out of a control.
for(const dialog of document.querySelectorAll("dialog")) {
  dialog.setAttribute("closedby","any");
  if("closedBy" in dialog) continue;
  let startedOutside=false;
  function outside(e) {
    const r=dialog.getBoundingClientRect();
    return e.target===dialog && (e.clientX<r.left || e.clientX>=r.right || e.clientY<r.top || e.clientY>=r.bottom);
  }
  dialog.addEventListener("pointerdown",e=>startedOutside=outside(e));
  dialog.addEventListener("click",e=>{
    if(startedOutside && outside(e)) dialog.close();
    startedOutside=false;
  });
}
function confirmAction(title,description,action,apply) {
  const dialog=$("confirmDialog");
  $("confirmTitle").textContent=title;
  $("confirmText").textContent=description;
  $("cancelConfirm").onclick=()=>dialog.close();
  $("acceptConfirm").textContent=action;
  $("acceptConfirm").onclick=()=>{dialog.close();apply();};
  dialog.showModal();
}
const page = () => deck.pages[index];
const tile = () => page().tiles[selected];
const snapshot = () => structuredClone({deck,index,selected});
const dirty = () => JSON.stringify(deck) !== saved;
const message=toast;
let layoutRevision;
async function request(data, validate = false, path = "/layout") {
  const headers = {"X-Zwei-Editor":"1", "X-Validate":validate ? "1":"0"};
  if (layoutRevision && data !== undefined && !validate && ["/layout","/refresh"].includes(path)) headers["X-Layout-Revision"]=layoutRevision;
  const response = await fetch(path, data === undefined ? {headers} :
    {method:"POST", headers:{...headers,"Content-Type":"application/json"}, body:JSON.stringify(data)});
  const result = await response.json();
  if (!response.ok) throw Error(result);
  if(["/layout","/phone-layout"].includes(path) && !validate) {
    const revision=response.headers.get("X-Layout-Revision");
    if(data!==undefined || !layoutRevision) layoutRevision=revision;
    else result.revision=revision;
  }
  return result;
}
function recordEdit() {
  past.push(snapshot());
  if (past.length > 80) past.shift();
  future.length = 0;
}
function edit(change) {
  recordEdit();
  change();
  render();
}
function restore(from,to) {
  if (!from.length) return;
  to.push(snapshot());
  ({deck,index,selected} = from.pop());
  render();
}
function button(parent,text,click) {
  const b = document.createElement("button");
  b.textContent = text;
  b.onclick = click;
  parent.append(b);
  return b;
}
function draggable(node, data) {
  node.draggable = true;
  node.ondragstart = e => {
    drag = data;
    e.dataTransfer.setData("text/plain", "ZweiScreen");
  };
  node.ondragend = () => drag = null;
}
function target(node, accepts, drop) {
  node.ondragover = e => { if (drag && accepts(drag)) { e.preventDefault(); node.classList.add("over"); } };
  node.ondragleave = () => node.classList.remove("over");
  node.ondrop = e => {
    e.preventDefault();
    node.classList.remove("over");
    if (drag && accepts(drag)) drop(drag,e);
    drag = null;
  };
}
const COLS=8, ROWS=4, CELLS=COLS*ROWS, MIN_SIZE=.5;
const roundCell=n=>Math.round(n*100)/100;
const clamp=(n,min,max)=>roundCell(Math.min(max,Math.max(min,n)));
const separated=(a,b)=>roundCell(a.x+a.w)<=b.x || roundCell(a.y+a.h)<=b.y ||
  roundCell(b.x+b.w)<=a.x || roundCell(b.y+b.h)<=a.y;
const isSlider=action=>["PC volume","PC brightness","Playback slider"].includes(action);
function fits(t,ignore=-1) {
  if(isSlider(t.action) && Math.max(t.w,t.h)<2*Math.min(t.w,t.h)) return false;
  const tiles=page().tiles;
  return (ignore>=0 || tiles.length<CELLS) && t.x>=0 && t.y>=0 &&
    t.w>=MIN_SIZE && t.h>=MIN_SIZE && roundCell(t.x+t.w)<=COLS && roundCell(t.y+t.h)<=ROWS &&
    tiles.every((o,i)=>i===ignore || separated(t,o));
}
const blank=(x,y)=>({x,y,w:1,h:1,action:"",label:"",color:"Dock"});
function freeSpot(t,near={x:0,y:0},ignore=-1) {
  // Include existing edges so fractional gaps remain usable.
  const xs=[0,COLS-t.w,clamp(near.x,0,COLS-t.w)];
  const ys=[0,ROWS-t.h,clamp(near.y,0,ROWS-t.h)];
  for(const o of page().tiles) {
    xs.push(roundCell(o.x+o.w),roundCell(o.x-t.w));
    ys.push(roundCell(o.y+o.h),roundCell(o.y-t.h));
  }
  let best,score=Infinity;
  for(const y of ys) for(const x of xs) {
    const d=near.auto ? y*COLS+x : (x-near.x)**2+(y-near.y)**2;
    if(d<score && fits({...t,x,y},ignore)) { best={x,y};score=d; }
  }
  return best;
}
function orientSlider(horizontal) {
  const t=tile();
  if(!t || !isSlider(t.action) || (t.w>t.h)===horizontal) return;
  const next={...t,w:t.h,h:t.w,rotation:0};
  const spot=freeSpot(next,t,selected);
  if(!spot) return message("No room to turn this slider. Shorten it or move nearby widgets first.",true);
  edit(()=>Object.assign(t,next,spot));
}
function place(data,x,y) {
  const i=data.tile ?? (x===undefined && tile()?.action==="" ? selected : -1);
  const t=i>=0 ? {...page().tiles[i]} : blank(0,0);
  if("action" in data && t.action!==data.action) {
    t.action=data.action;
    if(isSlider(t.action)) t.rotation=0;
    if(isSlider(t.action) && Math.max(t.w,t.h)<2*Math.min(t.w,t.h)) {
      const shapes=t.action==="Playback slider" ? [[3,1],[2,1],[1,3],[1,2]] : [[1,3],[1,2],[3,1],[2,1]];
      const shape=shapes.find(([w,h])=>x===undefined && i<0 ? freeSpot({...t,w,h}) :
        fits({...t,x:x??t.x,y:y??t.y,w,h},i));
      if(!shape) return message("Sliders need a free rectangle at least 1 × 2 or 2 × 1.",true);
      [t.w,t.h]=shape;
    }
    delete t.crops;
    delete t.musicFace;
    delete t.calendarFace;
    delete t.widgetBackground;
    delete t.widgetId;
    if(["Media","Time","Date","Now playing","Open Music"].includes(t.action)) t.widgetId=uid();
  }
  const pos=i>=0 ? {x:x??t.x,y:y??t.y} :
    freeSpot(t,x===undefined?{auto:true}:{x,y});
  if(!pos || !fits({...t,...pos},i)) return message("No room here. Resize a widget or move it into a free area.",true);
  edit(()=>{selected=i<0?page().tiles.length:i;page().tiles[selected]={...t,...pos};});
}
function positionBox(node,t) {
  if(hasFrame(t)) {
    // Use the grid as the size container, independent of preview scaling.
    const w=100*t.w/COLS, h=100*t.h/ROWS;
    const f=t.w===t.h ? (t.radius??0)/50 : 0;
    const side="min("+w+"cqw,"+h+"cqh)";
    const radius=frameRadius(t);
    node.style.borderRadius="calc(("+side+" - .52cqw) * "+radius/100+")";
    const extent=dimension=>"calc("+dimension+" * "+(1-f)+" + "+side+" * "+f+" - .52cqw)";
    Object.assign(node.style,{left:100*(t.x+t.w/2)/COLS+"%",top:100*(t.y+t.h/2)/ROWS+"%",
      translate:"-50% -50%",width:extent(w+"cqw"),height:extent(h+"cqh")});
    return;
  }
  Object.assign(node.style,{left:"calc("+100*t.x/COLS+"% + .26cqw)",top:"calc("+100*t.y/ROWS+"% + .26cqw)",
    width:"calc("+100*t.w/COLS+"% - .52cqw)",height:"calc("+100*t.h/ROWS+"% - .52cqw)"});
}
function geometryFields(t) {
  for(const k of ["x","y","w","h"]) $(k).value=t[k];
}
$("closePick").onclick=()=>$("pick").close();
function filterWidgets() {
  const query=$("widgetSearch").value.trim().toLowerCase();
  let matches=0;
  for(const section of $("widgetList").children) {
    const category=section.querySelector("h3")?.textContent.toLowerCase() || "";
    let found=false;
    for(const option of section.querySelectorAll("button")) {
      option.hidden=!(category+" "+option.textContent.toLowerCase()).includes(query);
      if(!option.hidden) { found=true; matches++; }
    }
    section.hidden=!found;
  }
  $("noWidgets").hidden=matches>0;
  $("widgetList").scrollTop=0;
}
$("widgetSearch").oninput=filterWidgets;
$("widgetSearch").onkeydown=e=>{
  const first=$("widgetList").querySelector("button:not([hidden])");
  if(e.key==="Enter") first?.click();
  if(e.key==="ArrowDown") { e.preventDefault(); first?.focus(); }
};
function chooseWidget(frame,i=-1) {
  const list=$("widgetList");
  list.replaceChildren();
  $("pickTitle").textContent=i<0?"Add widget":"Fill placeholder";
  $("widgetSearch").value="";
  function assign(action) {
    $("pick").close();
    if(i>=0) place({tile:i,action});
    else place({action},frame.x,frame.y);
    document.querySelector(".tile.selected")?.focus({preventScroll:true});
  }
  if(i<0) {
    const section=element("section","");
    button(section,"Empty placeholder",()=>assign("")).prepend(icon("plus"));
    list.append(section);
  }
  for(const [name,actions] of Object.entries({...config.groups,"Desktop shortcuts":[...Object.keys(config.added),...config.shortcuts]})) {
    const section=element("section",""), group=element("div","palette");
    for(const action of actions) button(group,titleOf(action),()=>assign(action)).prepend(icon(action));
    section.append(element("h3","",name),group);
    list.append(section);
  }
  filterWidgets();
  $("pick").showModal();
}
function enableGeometry(node,t,i) {
  for(const side of ["n","s","e","w","nw","ne","sw","se"]) {
    const handle=element("span","resize "+side);
    handle.dataset.side=side;
    handle.title="Drag to resize";
    node.append(handle);
  }
  node.onpointerdown=e=>{
    if(!e.isPrimary || e.button!==0) return;
    const side=e.target.dataset.side||"";
    const rect=$("canvas").getBoundingClientRect();
    let next=t, moved=false;
    const hold=t.action==="Media" && !side ? setTimeout(()=>{
      if(!node.isConnected) return;
      finish(false);
      node.releasePointerCapture(e.pointerId);
      openCrop(node);
    },500) : null;
    node.setPointerCapture(e.pointerId);
    node.onpointermove=event=>{
      if(event.pointerId!==e.pointerId) return;
      const dx=event.clientX-e.clientX,dy=event.clientY-e.clientY;
      if(!moved && Math.hypot(dx,dy)<3) return;
      clearTimeout(hold);
      moved=true;
      node.classList.add("resizing");
      const sx=dx*COLS/rect.width,sy=dy*ROWS/rect.height;
      const c={...t};
      if(!side) {
        c.x=clamp(t.x+sx,0,COLS-t.w);
        c.y=clamp(t.y+sy,0,ROWS-t.h);
      }
      if(side.includes("w")) { c.x=clamp(t.x+sx,0,t.x+t.w-MIN_SIZE);c.w=roundCell(t.x+t.w-c.x); }
      if(side.includes("n")) { c.y=clamp(t.y+sy,0,t.y+t.h-MIN_SIZE);c.h=roundCell(t.y+t.h-c.y); }
      if(side.includes("e")) c.w=clamp(t.w+sx,MIN_SIZE,COLS-t.x);
      if(side.includes("s")) c.h=clamp(t.h+sy,MIN_SIZE,ROWS-t.y);
      // Measure the capture zone on screen, including the dock's preview scale.
      const edges=[];
      const guides=$("canvas").style;
      guides.removeProperty("--snap-x");
      guides.removeProperty("--snap-y");
      function snap(axis,size,limit,pixels,low,high) {
        if(side && !side.includes(low) && !side.includes(high)) return;
        const start=c[axis], end=roundCell(start+c[size]);
        const lines=Array.from({length:limit+1},(_,j)=>j);
        page().tiles.forEach((o,j)=>{
          if(j!==i) lines.push(o[axis],roundCell(o[axis]+o[size]));
        });
        const options=[];
        for(const line of lines) {
          for(const fromStart of [true,false]) {
            if(side && !side.includes(fromStart?low:high)) continue;
            const delta=roundCell(line-(fromStart?start:end));
            if(Math.abs(delta)>Math.min(.2,12*limit/pixels)) continue;
            const candidate={...c};
            if(!side) candidate[axis]=roundCell(start+delta);
            else if(fromStart) { candidate[axis]=line; candidate[size]=roundCell(end-line); }
            else candidate[size]=roundCell(line-start);
            if(fits(candidate,i)) options.push({candidate,line,distance:Math.abs(delta)});
          }
        }
        const best=options.sort((a,b)=>a.distance-b.distance)[0];
        if(best) {
          Object.assign(c,best.candidate);
          guides.setProperty("--snap-"+axis,100*best.line/limit+"%");
          edges.push((axis==="x"?"Column ":"Row ")+best.line);
        }
      }
      snap("x","w",COLS,rect.width,"w","e");
      snap("y","h",ROWS,rect.height,"n","s");
      node.classList.toggle("snapped",edges.length>0);
      const valid=fits(c,i);
      node.classList.toggle("blocked",!valid);
      if(!valid) {
        $("previewNote").textContent=isSlider(c.action) && Math.max(c.w,c.h)<2*Math.min(c.w,c.h)
          ? "Sliders need a 2:1 or taller rectangle" : "Space occupied";
        return;
      }
      next=c;
      positionBox(node,c);
      if(i===selected && i>=0) geometryFields(c);
      if(isSlider(c.action)) node.classList.toggle("horizontal",c.w>c.h);
      if(c.action==="Media") node.classList.toggle("fitMedia",c.w===2 && c.h===3);
      $("previewNote").textContent=(edges.length ? edges.join(" + ")+" · " : "")+"X "+c.x+"   Y "+c.y+"   ·   "+c.w+" × "+c.h;
    };
    function finish(commit) {
      clearTimeout(hold);
      $("canvas").style.removeProperty("--snap-x");
      $("canvas").style.removeProperty("--snap-y");
      node.onpointermove=node.onpointerup=node.onpointercancel=node.onlostpointercapture=null;
      if(!moved || !node.isConnected) return;
      if(commit && next!==t && ["x","y","w","h"].some(k=>next[k]!==t[k])) {
        edit(()=>{selected=i<0?page().tiles.length:i;page().tiles[selected]=next;});
      } else render();
    }
    node.onpointerup=()=>finish(true);
    node.onpointercancel=node.onlostpointercapture=()=>finish(false);
  };
}
function move(from,to) {
  if (to < 0 || to >= deck.pages.length || from === to) return;
  edit(() => {
    deck.pages.splice(to,0,deck.pages.splice(from,1)[0]);
    index = to;
    selected = -1;
  });
}
function select(i) {
  index=i;
  selected=-1;
  document.querySelector(".properties").scrollTop=0;
  $("more").setAttribute("aria-expanded","false");
  render();
}
function addPage(copy) {
  if (deck.pages.length >= 16) return message("The deck holds up to 16 pages.",true);
  const p = copy ? structuredClone(page()) : {type:"Grid",name:"Custom",tiles:[]};
  if(copy) for(const t of p.tiles) if(t.widgetId) t.widgetId=uid();
  p.visible = deck.pages.filter(p => p.visible).length < 8;
  edit(() => { deck.pages.splice(++index,0,p); selected = -1; });
  if (!p.visible) message("Added as hidden. Hide another page to show this one.",true);
  if(!matchMedia("(max-width:960px)").matches) $("name").select();
  else $("stage").scrollIntoView({block:"nearest"});
}
// The phone draws these same 12-by-12 glyphs in Patterns.kt.
const glyphNames = {
  "Terminal": "terminal",
  "VS Code": "code",
  "Browser": "globe",
  "Files": "folder",
  "Spotify": "music",
  "Discord": "message-circle",
  "Snip": "scissors",
  "Task Manager": "activity",
  "Mute": "volume-x",
  "Screen Off": "monitor",
  "Lock": "lock",
  "Settings": "sliders",
  "Notepad": "file-text",
  "TextEdit": "edit-3",
  "Calculator": "hash",
  "Wi-Fi": "wifi",
  "Bluetooth": "bluetooth",
  "Crunchyroll": "crunchyroll",
  "JioHotstar": "hotstar",
  "Open Music": "music",
  "Open Clock": "clock",
  "Open Monitor": "monitor",
  "Open Media": "play",
  "Media": "play",
  "Media library": "folder",
  "Alarm": "bell",
  "Stopwatch": "stopwatch",
  "Pomodoro": "hourglass",
  "Previous": "skip-back",
  "Next": "skip-forward",
  "Play / Pause": "play",
  "Monitor: Standard": "display-spark",
  "Monitor: FPS1": "crosshair",
  "Monitor: FPS2": "target-lock",
  "Monitor: Racing": "checkered-flag",
  "Monitor: RTS": "chess-rook",
  "Monitor: Game 1": "arcade-ship",
  "Monitor: Game 2": "gamepad",
  "Monitor: Custom FPS2": "calibration"
};
const glyphs = {
  "crunchyroll": "....#####.....#######....####........###...###...##...#####.##...#########...#######.##...#####..###...###....####.........######.......####....",
  "hotstar": "........#...........#......#...###........#####......#######..#...#####......#.###......#...#......#....#.....#..#.......#..#..........#........",
  "stopwatch": "................####.........##.#......######.....##....##....#..#...#....#..##..#....#......#....##....##.....######...........................",
  "hourglass": "..............########.....#....#......##..##.......####.........##..........##.........####.......#....#......#.##.#.....########..............",
  "display-spark": ".............##########..#........#..#...#....#..#...#....#..#.#####..#..#...#....#..#...#....#..##########......##........######...............",
  "crosshair": ".................##..........##..........##..................###.##.###..###.##.###..................##..........##..........##.................",
  "target-lock": ".............###....###..#........#..#...##...#.....#..#.......#.##.#......#.##.#.......#..#.....#...##...#..#........#..###....###.............",
  "checkered-flag": "..............#########...###..##.#...###..##.#...#..##..##...#..##..##...#########...#...........#...........#..........###....................",
  "chess-rook": "..............##.##.##....##.##.##....########.....######.......####........####........####.......######.....########...##########.............",
  "arcade-ship": ".................##..........##.........####........#..#.....#..####..#..##########..##########..#.##..##.#.....####.........##.................",
  "gamepad": "...........................######.....##....##...#..#.....#..#.###..#.#..#..#....##..#.##..##.#..##......##.....................................",
  "calibration": "..............#...#...#..###..#...#..###..#...#...#...#..###..#...#..###..#...#...#...#..###..#...#..###..#...#...#...#...#...#...#.............",
  "terminal": ".............##########..#........#..#.#......#..#..#.....#..#...#....#..#..#.....#..#.#..###.#..#........#..##########.........................",
  "code": "...................#........#..#.......#...#.#....#...#...#..#....#....#..#...#...#....#.#...#......##..#........#..........#...................",
  "globe": "................####......##.#..##....#.#..#.#...#..#..#..#..##########..#..#..#..#...#.#..#.#....##..#.##......####............................",
  "folder": ".........................####........#...######..#........#..########.#..#.......##..#.......##..#.......##..#########..........................",
  "music": "...........................#####.....##.....##............#....####.......#....##............#.....####............##...........................",
  "message-circle": "..............########...#........#..#........#..#..#..#..#..#........#..#..####..#..#........#...#####.##........##............................",
  "scissors": ".....................##.........##....##...##....#..#.##......####...........##.......####.......#..#.##......##...##...........##..............",
  "activity": ".............##########..#........#..#......#.#..#.....#..#..#.#..#...#..##.##....#..#........#..#........#..##########.........................",
  "volume-x": ".................#..........##.......###.#.#..#..#...#..##...#...#..##...###.#.#..#.....##...........#..........................................",
  "monitor": ".............##########..#......#.#..#.....#..#..#....#...#..#...#....#..#..#.....#..##########......##........######...........................",
  "lock": "................####.......#....#......#....#.....########....#......#....#..##..#....#..##..#....#......#....########..........................",
  "sliders": "...............##........##..######....##..........................##....######..##........##..................##........##..######....##.......",
  "hash": "..............########....#......#....#.####.#....#......#....########....#......#....#.#..#.#....#......#....#.#..#.#....########..............",
  "grid": ".............####..####..#..#..#..#..#..#..#..#..####..####..........................####..####..#..#..#..#..#..#..#..#..####..####.............",
  "clock": "............................####.......#....#.....#...#..#....#...#..#....#...##.#....#......#.....#....#.......####............................",
  "bluetooth": ".............................#...........##........#.#.#........###..........#.#........###........#.#.#.........##.............................",
  "wifi": "............................####......##....##..................####.......#....#....................##.........................................",
  "bell": ".............................##.........#..#........#..#........#..#.......#....#.....########.......##.........................................",
  "skip-back": ".......................................#...#.......#..##.......#.###.......#.###.......#..##.......#...#........................................",
  "skip-forward": "........................................#...#.......##..#.......###.#.......###.#.......##..#.......#...#.......................................",
  "play": "........................................#...........###.........#####.......#####.......###.........#...........................................",
  "file-text": "..............######......#....##.....#....###....#......#....#.####.#....#......#....#.####.#....#......#....#.###..#....########..............",
  "edit-3": "..............######......#....##.....#....###....#......#....#.####.#....#......#....#.####.#....#......#....#.###..#....########.............."
};
function dockIcon(action) {
  if(action==="Lyrics" || isSlider(action) || shortcutIcon(action) || /^https?:\/\//i.test(config.added[action] || "")) return icon(action);
  const svg=icon("Dock",false), path=svg.firstChild;
  svg.setAttribute("viewBox","0 0 12 12");
  svg.classList.add("pixelIcon");
  const pattern=glyphs[glyphNames[action]] || glyphs.grid;
  path.setAttribute("d",Array.from(pattern,(c,i)=>c==="#" ? "M"+i%12+" "+Math.floor(i/12)+"h1v1h-1z" : "").join(""));
  return svg;
}
function dockInk(action, x, y) {
  if(action==="Spotify") return "#1ed760";
  if(action==="Crunchyroll") return "#ff782b";
  return (Math.floor(x)+Math.floor(y))%2 ? "#a4a4a0" : "#fa6b50";
}
const titleOf = action => action.replace(/^Monitor: /,"");
function element(tag,cls,text) {
  const node=document.createElement(tag);
  node.className=cls;
  if(text!==undefined) node.textContent=text;
  return node;
}
function dockDefaults() {
  return [...Object.keys(config.added),...(config.dockShortcuts || config.shortcuts)];
}
function dockSlots() {
  return page().dock || dockDefaults();
}
function dockSelect(position) {
  selected=position;
  render();
  $("canvas").querySelector(".appKey[aria-pressed=true]")?.focus({preventScroll:true});
}
function editDock(position,change) {
  const slots=dockSlots().slice();
  while(slots.length<=position) slots.push("");
  const backgrounds=Array.from({length:slots.length},(_,i)=>page().dockBackgrounds?.[i] || "default");
  change(slots,backgrounds);
  if(!slots.some(Boolean)) {
    render();
    return message("Keep at least one Dock button.",true);
  }
  edit(()=>{
    page().dock=slots;
    const keys=slots.map((name,i)=>name && backgrounds[i] || "default");
    if(keys.some(key=>key!=="default")) page().dockBackgrounds=keys;
    else delete page().dockBackgrounds;
    selected=position;
  });
}
function swapDock(from,to) {
  if(from===to || to<0 || to>=256) return;
  editDock(to,(slots,backgrounds)=>{
    while(slots.length<=from) slots.push("");
    [slots[from],slots[to]]=[slots[to],slots[from]];
    [backgrounds[from],backgrounds[to]]=[backgrounds[to],backgrounds[from]];
  });
}
const dockObserver=new ResizeObserver(entries=>{
  for(const {target} of entries) target.updateRange?.();
});
function renderDock(scene,scrollTop) {
  const slots=dockSlots();
  const count=Math.min(256,Math.max(12,Math.ceil(slots.length/12)*12));
  const pos=selected>=0 && selected<count ? selected : 0;
  for(let i=0;i<count;i++) {
    const name=slots[i]||"";
    const key=button(scene,"",()=>dockSelect(i));
    key.className="appKey"+(name?"":" empty");
    key.setAttribute("aria-label","Dock "+(i+1)+" · "+(name||"Empty"));
    key.setAttribute("aria-pressed",String(i===pos));
    key.tabIndex=i===pos?0:-1;
    key.style.setProperty("--ink",dockInk(name,i%4,Math.floor(i/4)));
    if(name) {
      const bg=page().dockBackgrounds?.[i];
      if(bg && bg!=="default") {
        paintBackground(key,bg,false);
        key.style.setProperty("--ink",patternInk(bg));
      }
      key.append(dockIcon(name),element("span","",name));
      draggable(key,{dock:i});
    } else key.append(icon("plus"));
    target(key,d=>"dock" in d,d=>swapDock(d.dock,i));
    key.onkeydown=e=>{
      const delta={ArrowLeft:-1,ArrowRight:1,ArrowUp:-4,ArrowDown:4}[e.key];
      if(!delta || i+delta<0 || i+delta>=count) return;
      e.preventDefault();
      if(e.shiftKey) swapDock(i,i+delta);
      dockSelect(i+delta);
    };
  }
  const action=$("dockAction"), position=$("dockPosition");
  action.replaceChildren(new Option("Empty slot",""));
  for(const [label,names] of [["Desktop shortcuts",dockDefaults()],["ZweiScreen",config.dockActions||[]]]) {
    const group=document.createElement("optgroup");
    group.label=label;
    for(const name of names) group.append(new Option(name,name));
    action.append(group);
  }
  action.value=slots[pos]||"";
  action.onchange=()=>editDock(pos,list=>{list[pos]=action.value;});
  position.replaceChildren();
  for(let i=0;i<count;i++) position.add(new Option((i+1)+" · "+(slots[i]||"Empty"),i));
  position.value=String(pos);
  position.onchange=()=>swapDock(pos,+position.value);
  $("dockClear").disabled=!slots[pos] || slots.filter(Boolean).length<=1;
  $("dockClear").onclick=()=>editDock(pos,list=>{list[pos]="";});
  $("dockReset").disabled=!page().dock;
  $("dockReset").onclick=()=>edit(()=>{delete page().dock;delete page().dockBackgrounds;selected=-1;});
  const bg=page().dockBackgrounds?.[pos] || "default";
  $("dockBackground").disabled=!slots[pos];
  $("dockBgName").textContent=backgroundOptions()[bg];
  paintBackground($("dockBackground").firstElementChild,bg,false);
  $("dockBackground").onclick=()=>pickBackground(bg,false,true,(key,all)=>{
    editDock(pos,(_,keys)=>{if(all) keys.fill(key); else keys[pos]=key;});
  });
  $("dockAdd").disabled=slots.length>=256 && !slots.includes("");
  $("dockAdd").onclick=()=>{
    const i=slots.includes("")?slots.indexOf(""):slots.length;
    if(i< count) dockSelect(i);
    else editDock(i,()=>{});
    $("dockAction").focus();
  };
  $("dockName").textContent=slots[pos]||"Empty slot";
  $("dockGlyph").replaceChildren(slots[pos]?dockIcon(slots[pos]):icon("plus"));
  $("dockGlyph").style.color=dockInk(slots[pos],pos%4,Math.floor(pos/4));
  $("dockHelp").textContent="Button "+(pos+1)+" · "+(page().dock?"Custom order":"Automatic order");
  const hint=$("hint");
  hint.append(icon("move"),element("span","","Drag to swap buttons"));
  function pager(label,direction,rows) {
    const b=button($("paging"),"",()=>shiftRows(rows));
    b.title=label;
    b.setAttribute("aria-label",label);
    b.prepend(icon(direction));
    b.className="secondary";
    return b;
  }
  const previous=count>12 ? pager("Previous","left",-3) : null;
  const next=count>12 ? pager("Next","right",3) : null;
  function shiftRows(rows) {
    const step=scene.children[4].offsetTop-scene.children[0].offsetTop;
    scene.scrollTop+=rows*step;
    updateRange();
    // The active arrow may become disabled on reaching either end.
    if(document.activeElement===document.body) (rows>0?previous:next)?.focus({preventScroll:true});
  }
  function updateRange() {
    if(!scene.isConnected) return;
    const step=scene.children[4].offsetTop-scene.children[0].offsetTop;
    const start=Math.round(scene.scrollTop/Math.max(step,1))*4;
    $("previewNote").textContent=(start+1)+"–"+Math.min(start+12,count)+" of "+count;
    if(previous) previous.disabled=scene.scrollTop<=1;
    if(next) next.disabled=scene.scrollTop+scene.clientHeight>=scene.scrollHeight-1;
  }
  scene.onscroll=updateRange;
  if(previous) {
    // Keep paging controls in sync when the preview is resized or expanded.
    dockObserver.observe(scene);
    scene.updateRange=updateRange;
  }
  scene.scrollTop=scrollTop;
  const key=scene.children[pos];
  const frame=scene.getBoundingClientRect(), rect=key.getBoundingClientRect();
  if(rect.top<frame.top-1) scene.scrollTop+=rect.top-frame.top;
  else if(rect.bottom>frame.bottom+1) scene.scrollTop+=rect.bottom-frame.bottom;
  updateRange();
  button(hint,"Edit button",()=>{
    if(document.body.classList.contains("expanded")) $("expand").click();
    $("dockSettings").scrollIntoView({block:"center"});
    $("dockAction").focus({preventScroll:true});
  }).className="editWidget";
}
function preview(p,dockScroll) {
  const scene=element("div","native "+p.type.toLowerCase());
  $("canvas").append(scene);
  if(p.type==="Dock") {
    renderDock(scene,dockScroll);
  } else if(p.type==="Clock") {
    const face=element("canvas","faceArt");
    face.id="facePreview";face.width=1320;face.height=600;
    scene.append(face);
    scheduleClock();
    document.fonts.ready.then(()=>drawClock());
  } else if(p.type==="Music") {
    const song=element("div","song");
    const controls=element("div","playback");
    controls.append(icon("Previous"),icon("Play / Pause"),icon("Next"));
    song.append(element("small","","NOW PLAYING"),element("b","","Desktop audio"),element("div","timeline"),controls);
    scene.append(song);
  } else if(p.type==="Media") {
    scene.append(icon("Media"),element("b","","Media library"),element("span","","Photos, GIFs and videos"));
  } else {
    const readings=p.type==="Metrics" ? [["CPU",32],["RAM",64],["GPU",46],["Network",18]] : [["Brightness",72],["Contrast",58],["Volume",42]];
    for(const [label,value] of readings) {
      const row=element("div","reading"), bar=element("div","timeline");
      bar.style.setProperty("--amount",value+"%");
      row.append(element("span","",label),bar,element("b","",value+"%"));
      scene.append(row);
    }
  }
}
$("preset").onchange=e=>edit(()=>{ tile().action=e.target.value; });
$("manageMedia").onclick=()=>{ $("artKind").value="media"; $("openArt").click(); };

$("deselect").onclick=()=>{selected=-1;render();};
$("expand").onclick=()=>{
  const full=document.body.classList.toggle("expanded");
  $("expand").replaceChildren(icon(full?"collapse":"expand"));
  $("expand").title=full?"Exit preview (Esc)":"Expand preview";
  $("expand").setAttribute("aria-label",$("expand").title);
  $("expand").setAttribute("aria-pressed",String(full));
  if(full) window.scrollTo(0,0);
  else $("stage").scrollIntoView({block:"nearest"});
};
document.addEventListener("keydown",e=>{
  if (!deck || document.querySelector("dialog[open]")) return;
  if(e.target.matches("input,select,textarea")) {
    if((e.ctrlKey||e.metaKey) && e.key.toLowerCase()==="s") {
      e.preventDefault();
      e.target.blur();
      $("save").click();
    } else if(e.key==="Enter" && e.target.matches("#label,#name,input[type=number]")) e.target.blur();
    return;
  }
  const key=e.key.toLowerCase();
  if(e.ctrlKey||e.metaKey) {
    const id=key==="s"?"save":key==="z"?(e.shiftKey?"redo":"undo"):key==="y"?"redo":null;
    if(id) { e.preventDefault(); $(id).click(); }
  } else if(key==="escape") {
    if(document.body.classList.contains("expanded")) $("expand").click();
    else if($("more").getAttribute("aria-expanded")==="true" && $("more").offsetWidth) {
      $("more").click();
      $("more").focus();
    } else if(tile()) $("deselect").click();
  } else if(e.defaultPrevented) return;
  else if(tile() && key==="delete") $("deleteTile").click();
  else if(tile() && key.startsWith("arrow") && !e.target.closest("#navIcons,.swatches")) {
    e.preventDefault();
    const step=e.shiftKey ? .1 : .01;
    place({tile:selected},roundCell(tile().x+step*((key==="arrowright")-(key==="arrowleft"))),
      roundCell(tile().y+step*((key==="arrowdown")-(key==="arrowup"))));
  }
});
const clockDefault = {face:"World map",color:"#ffc35a",brightness:100,military:false,seconds:true};
const clockConfig = () => ({...clockDefault,...deck.clock});
const tileInk = t => {
  if(t.color!=="Dock") return colors[t.color] || t.color;
  if(isSlider(t.action)) return "#c1cfeb";
  if(patterned(t)) return patternInk(t.widgetBackground);
  return dockInk(t.action,t.x,t.y);
};
function patternInk(key) {
  return [
    "ripple","clouds","cherries","plaid_stars","star_spiral","daisy_check","pink_cherries","citrus_berry"
  ].includes(key) ? "#293140" : "#ffffff";
}
let world, clockTimer;
function drawClock(settings=clockConfig()) {
  const canvas=$("facePreview");
  if(!canvas) return;
  const {face,color,military,seconds,brightness}=settings;
  const ctx=canvas.getContext("2d"), now=new Date(), hr=now.getHours();
  const two=n=>String(n).padStart(2,"0");
  const hh=military?two(hr):String(hr%12||12), mm=two(now.getMinutes()), ss=two(now.getSeconds());
  const period=military?"":hr<12?"AM":"PM";
  const time=hh+":"+mm;
  canvas.style.opacity=brightness/100;
  canvas.setAttribute("aria-label",face+" · "+time+" "+period);
  ctx.setTransform(2,0,0,2,0,0);
  ctx.clearRect(0,0,660,300);
  function label(value,x,y,size,ink=color,font="Geist",width=620) {
    ctx.fillStyle=ink;ctx.textAlign="center";ctx.textBaseline="middle";
    ctx.font="600 "+size+"px "+font;
    ctx.fillText(value,x,y,width);
  }
  function line(x,y,x2,y2,ink,w) {
    ctx.beginPath();ctx.moveTo(x,y);ctx.lineTo(x2,y2);
    ctx.lineWidth=w;ctx.strokeStyle=ink;ctx.lineCap="round";ctx.stroke();
  }
  const date=now.toLocaleDateString(undefined,{weekday:"short",month:"short",day:"numeric"}).toUpperCase();
  if(face==="World map") {
    if(!world) world=fetch("/clock-world").then(r=>r.text()).then(data=>{
      world=data.trim().split("\n");drawClock();
    }).catch(()=>{world=[];});
    if(Array.isArray(world)) {
      world.forEach((row,y)=>{
        for(let x=0;x<row.length;x++) if(row[x]==="1"){
          ctx.fillStyle=Math.cos((x/120+now.getUTCHours()/24)*Math.PI*2)>0?"#c6cdd8":"#545b67";
          ctx.fillRect(88+x*4.53,22+y*4.4,3,3);
        }
      });
    }
    label(time,93,228,37,color,"Geist",157);
    label([seconds?ss+" SEC":"",period].join(" "),93,261,14,"white");
  } else if(face==="Flip") {
    const parts=[two(Number(hh)),mm];if(seconds) parts.push(ss);
    const w=seconds?194:243;
    parts.forEach((v,i)=>{
      const x=330+(i-(parts.length-1)/2)*(w+12);
      ctx.fillStyle="#1c1c1c";ctx.beginPath();ctx.roundRect(x-w/2,36,w,199,11);ctx.fill();
      label(v,x,140,149,color,"Geist",w-16);line(x-w/2,135,x+w/2,135,"black",3);
    });
    label(date+"   "+period,330,266,15,"white");
  } else if(face==="Kubeon") {
    label(two(Number(hh))+":"+mm,330,160,213,color,"Kubeon, monospace",638);
  } else {
    const analog=face==="Analog";
    if(analog||seconds) for(let k=0;k<60;k++){
      const angle=k*Math.PI/30, u=Math.sin(angle),v=-Math.cos(angle);
      const r=analog?Math.min(319/Math.abs(u),138/Math.abs(v)):1/Math.max(Math.abs(u),Math.abs(v));
      const x=u*r*(analog?1:319),y=v*r*(analog?1:138);
      const length=analog&&k%5===0?36:13;
      line(330+x,150+y,330+x-x*length/Math.hypot(x,y),150+y-y*length/Math.hypot(x,y),
        analog?"#898989":k<now.getSeconds()?color:"#535353",k%5===0?3:2);
    }
    if(analog) {
      for(const [v,x,y] of [["12",330,55],["3",595,150],["6",330,245],["9",65,150]]) label(v,x,y,26);
      function hand(turns,len,w) {
        line(330,150,330+len*Math.sin(turns*2*Math.PI),150-len*Math.cos(turns*2*Math.PI),color,w);
      }
      hand((hr+now.getMinutes()/60)/12,70,9);hand(now.getMinutes()/60,123,7);
      if(seconds) hand(now.getSeconds()/60,138,2);
    } else {
      label(date,330,59,18,"white");label(time,330,155,135);label(period,330,239,16,"white");
    }
  }
}
function applyClock(change) {
  edit(()=>{deck.clock={...clockConfig(),...change};});
}
const palette = {
  Silver:"#bbbbbb", Mint:"#b7f2ca", Lavender:"#c8ceff", Coral:"#ffa6aa",
  Apricot:"#ffca80", Sky:"#c6e2ff", Gold:"#ffe169", Lilac:"#e8cffa",
  Seafoam:"#bffbe9", Teal:"#7acacd", Rose:"#eaa0bb", Sand:"#c4b891",
  Red:"#ff1616", Orange:"#fa6b50"
};
function markChoice(group,value) {
  for(const b of $(group).children) b.setAttribute("aria-pressed",b.value===String(value).toLowerCase());
}
for(const id of ["clockSwatches","tileSwatches"]) {
  for(const [name,color] of Object.entries(palette)) {
    const b=button($(id),"",()=>{
      if(id==="clockSwatches") {
        setClockColor(color);
        editingClockColor=false;
        clockPanel();
      } else if(tile().color!==color) edit(()=>tile().color=color);
    });
    b.value=color;
    b.title=name+" · "+color.toUpperCase();
    b.setAttribute("aria-label",name);
    b.style.setProperty("--sample",color);
  }
}
for(const direction of ["Vertical","Horizontal"]) {
  button($("sliderOrientation"),direction,()=>orientSlider(direction==="Horizontal")).value=direction.toLowerCase();
}
for(const angle of [0,90,180,270]) {
  const b=button($("rotation"),angle+"°",()=>{
    if((tile().rotation||0)!==angle) edit(()=>tile().rotation=angle);
  });
  b.value=angle;
}
$("addFrame").onclick=()=>place({action:""},0,0);
$("toggleDock").onclick=()=>{
  $("device").classList.add("dockChanging");
  const hidden=$("device").classList.toggle("hideDock");
  $("toggleDock").textContent=hidden?"Show dock":"Hide dock";
};
function clockPanel() {
  markChoice("clockSwatches",clockConfig().color);
  const c=clockConfig();
  $("clockFace").value=c.face;
  $("clockColor").value=$("clockHex").value=c.color;
  $("brightness").value=c.brightness;
  showRange($("brightness"));
  $("percent").textContent=c.brightness+"%";
  for(const key of ["military","seconds"]) $(key).checked=c[key];
  $("seconds").disabled=c.face==="Kubeon";
  $("military").disabled=c.face==="Analog";
  $("usePreview").hidden=!!deck.clock?.face;
  $("phoneClock").disabled=!deck.clock;
  $("clockSource").textContent=deck.clock?.face
    ? "Save and refresh to apply these settings to Clock and the Time widget."
    : deck.clock ? "Only the color will sync. Other settings stay on the phone."
    : "Using phone settings. The preview shows example values.";
}
$("usePreview").onclick=()=>applyClock({});
$("phoneClock").onclick=()=>edit(()=>{delete deck.clock;});
$("clockFace").onchange=e=>applyClock({face:e.target.value});
for(const name of ["military","seconds"]) $(name).onchange=e=>applyClock({[name]:e.target.checked});
$("brightness").oninput=e=>{
  $("percent").textContent=e.target.value+"%";
  drawClock({...clockConfig(),brightness:+e.target.value});
  document.querySelectorAll("#canvas .timeTile svg").forEach(svg=>svg.style.opacity=e.target.value/100);
};
$("brightness").onchange=e=>applyClock({brightness:+e.target.value});
function picker(id,hexId,previewColor,commit) {
  const color=$(id), hex=$(hexId);
  color.oninput=()=>{hex.value=color.value;previewColor(color.value);};
  color.onchange=()=>commit(color.value);
  hex.onchange=()=>{
    const value=hex.value.trim().replace(/^#?/,"#");
    if(!/^#[0-9a-f]{6}$/i.test(value)) {
      hex.value=color.value;message("Enter six hex digits, for example #FA6B50.",true);return;
    }
    commit(value.toLowerCase());
  };
}
// Keep the clock timer and every Time tile on the same color while the native
// picker is open. One continuous drag should create just one undo entry.
let editingClockColor=false;
function setClockColor(value) {
  const color=value.toLowerCase();
  if(deck.clock?.color===color) return;
  if(!editingClockColor) recordEdit();
  editingClockColor=true;
  deck.clock={...(config.clockColorOnly ? deck.clock : clockConfig()),color};
  markChoice("clockSwatches",color);
  drawClock();
  document.querySelectorAll("#canvas .timeTile").forEach(b=>b.style.setProperty("--ink",color));
  updateStatus();
}
$("clockColor").oninput=e=>{
  $("clockHex").value=e.target.value;
  setClockColor(e.target.value);
};
$("clockColor").onchange=e=>{
  setClockColor(e.target.value);
  editingClockColor=false;
  clockPanel();
};
function clockHexValue() {
  const raw=$("clockHex").value.trim().replace(/^#/,"");
  return /^[0-9a-f]{6}$/i.test(raw) ? "#"+raw.toLowerCase() : null;
}
$("clockHex").oninput=()=>{
  const value=clockHexValue();
  if(value) {
    $("clockColor").value=value;
    setClockColor(value);
  }
};
$("clockHex").onchange=()=>{
  const value=clockHexValue();
  if(value) setClockColor(value);
  else message("Enter six hex digits, for example #FA6B50.",true);
  editingClockColor=false;
  clockPanel();
};
$("clockHex").onkeydown=e=>{if(e.key==="Enter") e.target.blur();};
picker("color","colorHex",color=>document.querySelector(".tile.selected")?.style.setProperty("--ink",color),
  color=>edit(()=>{tile().color=color;}));
$("autoColor").onclick=()=>edit(()=>{tile().color="Dock";});
const timeMeasure=document.createElement("canvas").getContext("2d");
function drawTimeTiles() {
  const now=new Date(), h=now.getHours();
  const digits=n=>String(n).padStart(2,"0");
  const time=digits(clockConfig().military?h:h%12||12)+":"+digits(now.getMinutes());
  // SVG text bounds include line spacing. Measure the actual ink at the same
  // baseline and use it as the viewBox, so resizing never adds letterboxing.
  timeMeasure.font="1000px Kubeon, monospace";
  timeMeasure.textRendering="geometricPrecision";
  const m=timeMeasure.measureText(time);
  const box=[-m.actualBoundingBoxLeft,-m.actualBoundingBoxAscent,
    m.actualBoundingBoxLeft+m.actualBoundingBoxRight,
    m.actualBoundingBoxAscent+m.actualBoundingBoxDescent];
  for(const face of document.querySelectorAll("#canvas .timeTile svg")) {
    face.querySelector("text").textContent=time;
    face.setAttribute("viewBox",box.join(" "));
  }
}
function scheduleClock() {
  clearInterval(clockTimer);
  if(document.hidden) return;
  if($("facePreview")) {
    drawClock();
    clockTimer=setInterval(()=>drawClock(),clockConfig().seconds && clockConfig().face!=="Kubeon"?1000:60000);
  } else if(document.querySelector("#canvas .timeTile")) {
    drawTimeTiles();
    document.fonts.load("1000px Kubeon","0123456789:").then(drawTimeTiles,()=>{});
    clockTimer=setTimeout(scheduleClock,60000-Date.now()%60000);
  }
}
document.addEventListener("visibilitychange",scheduleClock);
let noticeTimer;
function toast(text,error=false) {
  clearTimeout(noticeTimer);
  $("notice").hidden=false;
  $("notice").textContent=text;
  $("notice").className=error?"error":"";
  noticeTimer=setTimeout(()=>$("notice").hidden=true,4500);
}

const uid=()=>crypto.randomUUID().replaceAll("-","");
function identifyWidgets(layout) {
  layout.pages.forEach((p,i)=>p.tiles.forEach((t,j)=>{
    if(["Media","Time","Date","Now playing","Open Music"].includes(t.action)) t.widgetId??="legacy_"+i+"_"+j;
  }));
  return layout;
}
function navSymbol(p) {
  const svg=icon(p.type,false);
  if(p.navIcon && Object.hasOwn(config.navIcons,p.navIcon)) {
    svg.firstChild.setAttribute("d",config.navIcons[p.navIcon]);
    svg.classList.add("symbol");
    if(p.navIcon.startsWith("Website · ")) svg.classList.add("logo");
  }
  return svg;
}
function symbolGroup(key) {
  if(key.startsWith("Website · ")) return "sites";
  if(key.endsWith("(approx.)")) return "approx";
  if(key.startsWith("Star ")) return "stars";
  if(key.startsWith("Shape ")) return "shapes";
  return "original";
}
$("symbolGroup").onchange=()=>renderSymbols(page());
function renderSymbols(p) {
  $("navSample").replaceChildren(navSymbol(p));
  symbolGrid($("navIcons"),$("symbolGroup").value,p.navIcon,icon(p.type,false),"Default icon",key=>edit(()=>{
    if(key) page().navIcon=key; else delete page().navIcon;
  }));
}
function symbolGrid(grid,group,current,fallback,defaultLabel,select) {
  if(grid.dataset.group!==group) {
    grid.dataset.group=group;
    grid.replaceChildren();
    grid.scrollTop=0;
    for(const key of ["",...Object.keys(config.navIcons)]) {
      if(key && group && symbolGroup(key)!==group) continue;
      const b=button(grid,"",()=>select(key));
      b.type="button";
      b.title=key||defaultLabel;
      b.dataset.symbol=key;
      b.setAttribute("aria-label",b.title);
      b.append(navSymbol({type:"Dock",navIcon:key}));
    }
  }
  grid.firstElementChild.replaceChildren(fallback);
  for(const b of grid.children) {
    const selected=String((current||"")===b.dataset.symbol);
    b.tabIndex=selected==="true"?0:-1;
    if(b.getAttribute("aria-pressed")!==selected) b.setAttribute("aria-pressed",selected);
  }
  if(!grid.querySelector('[tabindex="0"]')) grid.firstElementChild.tabIndex=0;
}
// Large symbol collections should be a single Tab stop, like the Dock.
for(const grid of [$("navIcons"),$("shortcutIcons")]) {
  grid.onkeydown=e=>{
    const columns=getComputedStyle(grid).gridTemplateColumns.split(" ").length;
    const delta={ArrowLeft:-1,ArrowRight:1,ArrowUp:-columns,ArrowDown:columns}[e.key];
    if(!delta) return;
    e.preventDefault();
    const target=Array.from(grid.children).indexOf(e.target)+delta;
    grid.children[target]?.focus();
  };
}
function showRange(input) {
  input.style.setProperty("--level",input.value+"%");
  input.setAttribute("aria-valuetext",input.value+"%");
}
for(const slider of document.querySelectorAll('input[type="range"]')) {
  slider.addEventListener("input",()=>showRange(slider));
}
const faceTiles=new Set(["Media","Time","Date","Open Clock","Now playing","Open Music"]);
const patterned=t=>t.widgetBackground && t.widgetBackground!=="default";
const hasFrame=t=>faceTiles.has(t.action) || (patterned(t) && !isSlider(t.action)) || t.radius!=null || t.border>0;
function frameRadius(t) {
  if(t.radius!=null) return t.radius;
  if(isSlider(t.action)) return 50;
  return t.action==="Time" || patterned(t) ? 0 : 12;
}
function paintFrame(b,t) {
  if(!b || !hasFrame(t)) return;
  const radius=frameRadius(t);
  const clock=["Time","Date"].includes(t.action);
  if(clock) b.style.background="transparent";
  const width=clock ? 0 : t.border??0;
  const color=t.borderColor??"#ffffff";
  positionBox(b,t);
  b.style.setProperty("--digit-scale",1-radius*.0059);
  b.style.border=width+"px solid "+color;
}
$("musicFace").onchange=e=>edit(()=>{ tile().musicFace=e.target.value; });
$("calendarFace").onchange=e=>edit(()=>{ tile().calendarFace=e.target.value; });
function backgroundOptions() {
  return {default:"Default",gingham:"Gingham",...config.widgetWallpapers};
}
function paintBackground(node,key,slider) {
  const photo=Object.hasOwn(config.widgetWallpapers,key);
  node.classList.toggle("woven",key==="gingham" || (slider && key==="default"));
  node.classList.toggle("wallpaper",photo);
  node.style.setProperty("--wallpaper",photo?'url("/widget-background/'+key+'")':"none");
}
$("closeBackground").onclick=()=>$("backgroundPicker").close();
$("widgetBackground").onclick=()=>{
  const t=tile();
  pickBackground(t.widgetBackground || "default",isSlider(t.action),false,key=>edit(()=>{
    if(key==="default") delete t.widgetBackground;
    else t.widgetBackground=key;
  }));
};
function pickBackground(current,slider,dock,apply) {
  const choices=$("backgroundChoices");
  $("backgroundTitle").textContent=dock?"Dock background":"Widget background";
  $("dockAllRow").hidden=!dock;
  $("dockAll").checked=false;
  choices.replaceChildren();
  for(const [key,name] of Object.entries(backgroundOptions())) {
    const active=key===current;
    const option=button(choices,name,()=>{
      $("backgroundPicker").close();
      const all=dock && $("dockAll").checked;
      if(!active || all) apply(key,all);
    });
    option.setAttribute("aria-pressed",String(active));
    const sample=element("span","bgSample");
    paintBackground(sample,key,slider);
    if(active) sample.append(icon("check"));
    option.prepend(sample);
  }
  $("backgroundPicker").showModal();
  const selectedOption=choices.querySelector('[aria-pressed="true"]');
  selectedOption.focus({preventScroll:true});
  selectedOption.scrollIntoView({block:"nearest"});
}
function frameControls(t) {
  $("widgetBackground").hidden=config.fixedBackgrounds.includes(t.action);
  if(!$("widgetBackground").hidden) {
    const key=t.widgetBackground || "default";
    $("bgName").textContent=backgroundOptions()[key];
    paintBackground($("widgetBackground").firstElementChild,key,isSlider(t.action));
  }
  $("calendarFaceRow").hidden=!["Date","Time"].includes(t.action);
  $("calendarFace").value=t.calendarFace||"classic";
  $("musicFaceRow").hidden=!["Now playing","Open Music"].includes(t.action);
  $("musicFace").value=t.musicFace||"case";
  $("faceHelp").hidden=$("calendarFaceRow").hidden && $("musicFaceRow").hidden;
  $("frameControls").hidden=!t.action || ["Time","Date"].includes(t.action);
  if($("frameControls").hidden) return;
  $("radius").value=2*(frameRadius(t));
  $("border").value=Math.round((t.border??0)*100/12);
  $("borderColor").value=$("borderHex").value=t.borderColor??"#ffffff";
  frameReadout();
}
function frameReadout() {
  $("roundValue").textContent=$("radius").value+"%";
  $("borderValue").textContent=$("border").value+"%";
  showRange($("radius"));
  showRange($("border"));
}
function previewFrame(changes) {
  frameReadout();
  const b=document.querySelector(".tile.selected");
  if(b) paintFrame(b,{...tile(),radius:+$("radius").value/2,...changes});
}
function commitFrame(changes) {
  recordEdit();
  Object.assign(tile(),{radius:+$("radius").value/2},changes);
  frameControls(tile());
  paintFrame(document.querySelector(".tile.selected"),tile());
  updateStatus();
}
for(const k of ["radius","border"]) {
  const setting=()=>({[k]:$(k).valueAsNumber*(k==="radius"?50:12)/100});
  $(k).oninput=()=>previewFrame(setting());
  $(k).onchange=()=>commitFrame(setting());
}
picker("borderColor","borderHex",color=>previewFrame({borderColor:color}),color=>commitFrame({borderColor:color}));
$("frameReset").onclick=()=>edit(()=>{
  for(const k of ["radius","border","borderColor"]) delete tile()[k];
});
function render() {
  renderSymbols(page());
  clearInterval(clockTimer);
  editingClockColor=false;
  $("clockSettings").hidden=page().type!=="Clock" && tile()?.action!=="Time";
  if(!$("clockSettings").hidden) clockPanel();
  const p = page(), grid = p.type === "Grid";

  const visibleCount=deck.pages.filter(p=>p.visible).length;
  $("count").textContent=visibleCount+" / 8 visible";
  $("add").disabled=$("duplicate").disabled=deck.pages.length>=16;
  $("add").title=$("add").disabled?"Maximum of 16 pages":"Add an empty 8 × 4 grid";
  $("pageType").textContent=grid?"Custom grid":"Built-in";
  $("remove").disabled=p.visible && visibleCount===1;
  $("position").textContent=(index+1)+" of "+deck.pages.length;
  $("dockSettings").hidden=p.type!=="Dock";
  $("badge").textContent=!p.visible?"Hidden on phone":grid?"8 × 4 grid":"";
  $("paging").replaceChildren($("previewNote"));
  $("previewNote").textContent=grid?p.tiles.length+" / "+CELLS+" placements":"Sample preview";
  displayBrightness(deck.wallpaperBrightness ?? 42);
  $("device").classList.remove("dockChanging");
  $("stage").classList.toggle("gridStage",grid);
  $("toggleDock").hidden=!grid;
  $("addFrame").hidden=!grid;
  $("addFrame").disabled=grid && p.tiles.length>=CELLS;
  $("up").disabled = index === 0;
  $("down").disabled = index === deck.pages.length-1;
  $("name").value = $("title").textContent = p.name;
  $("visible").checked = p.visible;
  $("visible").disabled = p.visible && visibleCount===1;
  $("gridActions").hidden = !grid;
  const selecting = $("inspector").hidden && !!tile();
  $("inspector").hidden = !tile();
  if(selecting) document.querySelector(".properties").scrollTop=0;
  // Rendering replaces the canvas and navigation. Keep keyboard focus on the
  // equivalent control without scrolling the whole editor back to the top.
  const focus=document.activeElement;
  const onPage=$("pages").contains(focus), onNav=$("nav").contains(focus);
  const onCanvas=$("canvas").contains(focus);
  dockObserver.disconnect();
  const dockScroll=$("canvas").querySelector(".native.dock")?.scrollTop || 0;
  for (const id of ["pages","nav","canvas"]) $(id).replaceChildren();
  deck.pages.forEach((item,i) => {
    const b = button($("pages"),"",() => select(i));
    b.append(navSymbol(item),element("span","",item.name));
    b.title=item.name+(item.visible?"":" (hidden)");
    b.setAttribute("aria-label",b.title);
    b.onkeydown=e=>{
      if(!e.altKey && !e.ctrlKey && !e.metaKey && ["ArrowUp","ArrowDown","ArrowLeft","ArrowRight"].includes(e.key)) {
        e.preventDefault();
        const to=i+(/Up|Left/.test(e.key)?-1:1);
        if(e.shiftKey) move(i,to);
        else $("pages").children[to]?.focus();
      }
    };
    b.setAttribute("aria-current",i===index?"page":"false");
    const tag = document.createElement("small");
    tag.append(icon(item.visible?"grip":"hidden"));
    b.append(tag);
    draggable(b,{page:i});
    target(b,d => "page" in d,d => move(d.page,i));
    if (i === index) b.className = "current";
    if(!item.visible) b.classList.add("hiddenPage");
    if(item.visible) {
      const nav=button($("nav"),"",()=>select(i));
      nav.append(navSymbol(item),element("span","",item.name));
      nav.className=b.className;
      nav.title=item.name;
      if(i===index) nav.setAttribute("aria-current","page");
    }
  });
  if(matchMedia("(max-width:760px)").matches) {
    const rail=$("pages"), current=rail.querySelector(".current");
    const delta=current.getBoundingClientRect().left-rail.getBoundingClientRect().left;
    if(delta<0 || delta+current.offsetWidth>rail.clientWidth)
      rail.scrollLeft += delta-(rail.clientWidth-current.offsetWidth)/2;
  }
  const canvas = $("canvas");
  $("hint").replaceChildren();
  if (!grid) {
    preview(p,dockScroll);
    if(p.type!=="Dock") {
      if(p.type==="Media") {
        button($("hint"),"Manage media",()=>$("manageMedia").click()).prepend(icon("Media"));
      } else {
        $("hint").append(icon("info"),element("span","",p.type==="Clock"?"Hold the clock on your phone to change settings.":"Fixed controls"));
        if(p.type!=="Clock") button($("hint"),"Create a custom grid",addGrid);
      }
    }
  } else {
    $("hint").append(icon(tile()?"move":"info"),element("span","",tile()?"Drag to move or resize from an edge.":"Select a cell to add a widget."));
    for(let j=0;j<CELLS;j++) {
      const frame=blank(j%COLS,Math.floor(j/COLS));
      const cell=button(canvas,"",()=>chooseWidget(frame));
      cell.className="cell";
      positionBox(cell,frame);
      cell.setAttribute("aria-label","Add widget · Column "+(frame.x+1)+", row "+(frame.y+1));
      if(fits(frame)) enableGeometry(cell,frame,-1);
      else {
        cell.classList.add("partial");
        // Keep fractional gaps clickable for nearest-space placement. Only whole
        // cells have a visible + target in the keyboard sequence.
        cell.tabIndex=-1;
        if(p.tiles.some(t=>t.x<=frame.x && t.y<=frame.y && t.x+t.w>=frame.x+1 && t.y+t.h>=frame.y+1))
          cell.hidden=true;
      }
      target(cell,d=>"action" in d,(d,event)=>{
        const r=canvas.getBoundingClientRect();
        place(d,roundCell((event.clientX-r.left)*COLS/r.width-.5),
          roundCell((event.clientY-r.top)*ROWS/r.height-.5));
      });
    }
    p.tiles.forEach((t,i) => {
      const b = button(canvas,"",() => { selected = i; render(); });
      b.append(element("span","tileLabel",t.label || titleOf(t.action).replace(/^Open /,"")));
      b.setAttribute("aria-label",t.label || t.action);
      b.className = "tile"+(selected === i ? " selected" : "");
      b.setAttribute("aria-pressed",String(selected===i));
      positionBox(b,t);
      b.frameData=t;
      if(hasFrame(t)) paintFrame(b,t);
      enableGeometry(b,t,i);
      if(!t.action) {
        b.classList.add("placeholder");
        b.setAttribute("aria-label","Empty placeholder");
        b.querySelector(".tileLabel").remove();
        b.prepend(icon("plus"));
        b.onclick=()=>{selected=i;render();chooseWidget(t,i);};
        target(b,d=>"action" in d,d=>place({tile:i,action:d.action}));
        return;
      }
      b.style.setProperty("--ink",tileInk(t));
      const val = document.createElement("b");
      if(Object.hasOwn(sample,t.action)) {
        val.textContent=sample[t.action];
        if(t.action==="Date" && t.w===1) {
          val.textContent=new Date().toLocaleDateString(undefined,{day:"numeric",month:"short"});
          val.className="compactDate";
        }
      }
      else val.append(dockIcon(t.action));

      b.prepend(val);
      if(!config.fixedBackgrounds.includes(t.action)) {
        const key=t.widgetBackground || "default";
        paintBackground(b,key,isSlider(t.action));
        if(!isSlider(t.action) && key!=="default") {
          b.classList.add("controlTile");
        }
      }
      if(isSlider(t.action)) {
        b.classList.add("pcSlider");
        if(t.action==="Playback slider") {
          b.classList.add("playbackSlider");
          b.append(element("span","elapsedTime","01:03"),element("span","totalTime","03:30"));
        }
        b.classList.toggle("horizontal",t.w>t.h);
        b.title=t.action+" · Drag on the phone to adjust. Keep the long side at least twice the short side.";
      }
      if(["Open Music","Now playing"].includes(t.action)) {
        b.classList.add("albumTile");
        if(/^cassette_[4-7]$/.test(t.musicFace)) {
          b.dataset.face="tape";
          const shell=element("img","tape");
          shell.alt="";
          shell.decoding="async";
          shell.src="/widget-face/"+t.musicFace+".webp";
          b.append(shell);
        } else if(t.musicFace!=="cover") {
          b.dataset.face=t.musicFace==="vinyl"?"vinyl":"case";
          b.classList.toggle("spinning",t.musicFace==="spin");
          b.append(element("span","disc"));
          if(t.musicFace==="vinyl") b.append(element("span","trackInfo","Artist\nTrack title\n0:42 / 3:30"));
        }
        val.remove();
        b.querySelector(".tileLabel").remove();
        b.title="Tap to play or pause. Swipe left for next, right for previous." +
          (t.action==="Open Music" ? " Hold to open the player." : "");
      }
      if(["Time","Date"].includes(t.action) && t.calendarFace && t.calendarFace!=="classic") {
        b.querySelector(".tileLabel").remove();
        const preview=element("img","calendarPreview");
        preview.src="/widget-face/"+encodeURIComponent(t.calendarFace);
        preview.alt="Sample "+t.calendarFace+" face";
        b.title="Sample face. Swipe up or down on your phone to change it.";
        val.replaceWith(preview);
      } else if(t.action==="Time") {
        const clock=clockConfig();
        b.querySelector(".tileLabel").remove();
        val.replaceChildren();
        const face=document.createElementNS("http://www.w3.org/2000/svg","svg");
        face.setAttribute("preserveAspectRatio","none");
        const text=document.createElementNS(face.namespaceURI,"text");
        face.append(text);
        face.style.opacity=clock.brightness/100;
        b.style.setProperty("--ink",clock.color);
        b.classList.add("timeTile");
        b.title="Tap on the phone to open clock settings.";
        val.replaceWith(face);
      }
      if(t.action==="Media") {
        b.classList.toggle("fitMedia",t.w===2 && t.h===3);
        b.classList.add("mediaTile");
        b.title="Hold to adjust the crop. Swipe on your phone to browse.";
        b.oncontextmenu=e=>e.preventDefault();
      }
      const content=element("span","tileContent");
      content.append(...Array.from(b.childNodes).filter(n=>!n.classList?.contains("resize")));
      const angle=isSlider(t.action)?0:(t.rotation||0);
      content.style.transform="rotate("+angle+"deg)";
      if(angle%180) content.classList.add("sideways");
      b.append(content);
      if(t.action==="Media") previewMedia(b);

    });
    scheduleClock();
    if (tile()) {
      $("presetRow").hidden = !tile().action.startsWith("Monitor: ");
      $("preset").value = tile().action;
      frameControls(tile());
      $("adjustCrop").hidden=tile().action!=="Media";
      $("adjustCrop").onclick=()=>openCrop(document.querySelector(".tile.selected"));
      $("manageMedia").hidden = !["Media","Media library"].includes(tile().action);
      $("action").replaceChildren(icon(tile().action),document.createTextNode(tile().action || "Empty placeholder"));
      button($("hint"),"Edit widget",() => {
        if (document.body.classList.contains("expanded")) $("expand").click();
        $("inspector").scrollIntoView({block:"start"});
        $("w").focus({preventScroll:true});
      }).className="editWidget";
      $("color").value=$("colorHex").value=tileInk(tile());
      const slider=isSlider(tile().action);
      $("rotationRow").hidden=slider;
      $("sliderOrientationRow").hidden=!slider;
      if(slider) markChoice("sliderOrientation",tile().w>tile().h?"Horizontal":"Vertical");
      else markChoice("rotation",tile().rotation||0);
      markChoice("tileSwatches",tileInk(tile()));
      $("fillFrame").hidden=!!tile().action;
      $("fillFrame").onclick=()=>chooseWidget(tile(),selected);
      $("label").parentElement.hidden=["","Time","Media"].includes(tile().action) || isSlider(tile().action);
      $("autoColor").disabled=tile().color==="Dock";
      $("tileColorRow").hidden=["","Media","Time"].includes(tile().action);
      $("label").placeholder = tile().action;
      geometryFields(tile());
      $("label").value=tile().label;
    }
  }
  const nextFocus=onPage ? $("pages").querySelector(".current") :
    onNav ? $("nav").querySelector(".current") :
    onCanvas ? canvas.querySelector(".tile.selected,.appKey[aria-pressed=true]") ||
      canvas.querySelector(".cell:not(.partial),.tile") : null;
  nextFocus?.focus({preventScroll:true});
  if(nextFocus && (onCanvas||onNav) && document.body.classList.contains("expanded"))
    nextFocus.scrollIntoView({block:"nearest",inline:"nearest"});
  updateStatus();
}
function updateStatus() {
  $("undo").disabled=!past.length;
  $("redo").disabled=!future.length;
  const pending=dirty();
  if($("status").classList.contains("pending")===pending && $("status").querySelector("svg")) return;
  $("status").className=pending?"pending":"";
  $("status").replaceChildren(icon(pending?"info":"saved",false),document.createTextNode(pending?"Unsaved changes":"Saved on PC"));
  $("status").title=$("status").textContent;
}
function replace(data) {
  edit(() => { deck = identifyWidgets(structuredClone(data)); index = 0; selected = -1; });
}
function addGrid() {
  if(document.body.classList.contains("expanded")) $("expand").click();
  $("more").setAttribute("aria-expanded","false");
  addPage(false);
}
$("add").onclick = addGrid;
$("duplicate").onclick = () => addPage(true);
$("remove").onclick = () => {
  if (deck.pages.length === 1 || (page().visible && deck.pages.filter(p=>p.visible).length===1))
    return message("Keep at least one page visible.",true);
  edit(() => { deck.pages.splice(index,1); index = Math.max(0,index-1); selected = -1; });
};
$("reset").onclick = () => { confirmAction("Restore the six original pages?","You can undo this before leaving the editor.","Restore defaults",()=>replace(config.defaults)); };
$("up").onclick = () => move(index,index-1);
$("down").onclick = () => move(index,index+1);
$("visible").onchange = e => {
  if(e.target.checked && deck.pages.filter(p=>p.visible).length>=8) {
    e.target.checked=false;
    return message("Hide another page first. The phone can show up to eight.",true);
  }
  edit(() => page().visible = e.target.checked);
};
// A blur happens before click. Keep the pressed canvas or page button in
// the DOM when a label is committed so the click still reaches its target.
$("name").onchange=e=>{
  const name=e.target.value.trim() || page().type;
  e.target.value=name;
  if(name===page().name) return;
  recordEdit();
  page().name=$("title").textContent=name;
  for(const button of document.querySelectorAll("#pages .current,#nav .current")) {
    button.querySelector("span").textContent=name;
    button.title=name+(page().visible?"":" (hidden)");
    button.setAttribute("aria-label",button.title);
  }
  updateStatus();
};
$("deleteTile").onclick = () => edit(() => { page().tiles.splice(selected,1); selected = -1; });
$("label").onchange=e=>{
  if(tile().label===e.target.value) return;
  recordEdit();
  tile().label=e.target.value;
  const node=document.querySelector(".tile.selected"), label=node.querySelector(".tileLabel");
  if(label) label.textContent=tile().label || titleOf(tile().action).replace(/^Open /,"");
  node.setAttribute("aria-label",tile().label || tile().action);
  updateStatus();
};
for(const k of ["x","y","w","h"]) {
  $(k).onchange=e=>{
    const val=roundCell(e.target.valueAsNumber);
    if(!fits({...tile(),[k]:val},selected)) {
      geometryFields(tile());
      return message(isSlider(tile().action) ? "Keep sliders clear of other widgets and at least twice as long as they are wide." :
        "Keep the frame inside the panel and clear of other widgets.",true);
    }
    if(tile()[k]!==val) edit(()=>tile()[k]=val);
  };
}
$("undo").onclick = () => restore(past,future);
$("redo").onclick = () => restore(future,past);
function displayBrightness(value) {
  $("wallLevel").value=value;
  showRange($("wallLevel"));
  $("wallPercent").textContent=value+"%";
  $("wall").style.setProperty("--dim",(100-value)+"%");
}
$("wallToggle").onclick=()=>{
  const controls=$("wallControls");
  controls.hidden=!controls.hidden;
  $("wallToggle").setAttribute("aria-expanded",String(!controls.hidden));
};
$("wallLevel").oninput=e=>displayBrightness(e.target.valueAsNumber);
$("wallLevel").onchange=e=>edit(()=>deck.wallpaperBrightness=e.target.valueAsNumber);
$("refreshPhone").onclick=()=>saveLayout(true);
$("save").onclick=()=>saveLayout(false);
async function saveLayout(refresh) {
  if (!deck || $("save").disabled) return;
  const trigger=refresh?$("refreshPhone"):$("save");
  const hadFocus=document.activeElement===trigger;
  trigger.setAttribute("aria-busy","true");
  $("save").disabled = $("refreshPhone").disabled = true;
  try {
    if(!refresh || dirty()) saved = JSON.stringify(await request(deck));
    updateStatus();
    if(refresh) {
      await request({},false,"/refresh");
      toast("Refresh requested. Open ZweiScreen within a minute on USB or Wi-Fi.");
    } else toast("Saved on PC. Click Refresh phone to apply.");
  } catch(e) { message(e.message,true); }
  finally {
    trigger.removeAttribute("aria-busy");
    $("save").disabled = $("refreshPhone").disabled = false;
    if(hadFocus && document.activeElement===document.body) trigger.focus({preventScroll:true});
  }
};
$("download").onclick = () => {
  if (!deck) return;
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([JSON.stringify(deck,null,2)],{type:"application/json"}));
  a.download = "ZweiScreen-layout.json";
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href),1000);
};
$("importFile").onclick = () => $("file").click();
$("file").onchange = async e => {
  try {
    const file = e.target.files[0];
    if (!file) return;
    if (file.size > 131072) throw Error("Choose a layout file up to 128 KiB.");
    replace(await request(JSON.parse(await file.text()),true));
    message("Layout imported. Save to keep it on this PC.");
  } catch(error) {
    message(error instanceof SyntaxError ? "Choose a valid JSON layout exported from ZweiScreen." : error.message,true);
  } finally { e.target.value = ""; }
};
window.onbeforeunload = e => { if (deck && dirty()) { e.preventDefault(); e.returnValue = ""; } };
request().then(data => {
  config = data;
  for(const name of data.faces) $("clockFace").add(new Option(name,name));
  deck = identifyWidgets(data.layout);
  saved = JSON.stringify(deck);
  for(const action of data.groups.Monitor.filter(a=>a.startsWith("Monitor: ")))
    $("preset").add(new Option(titleOf(action),action));
  renderApps();
  $("startup").hidden=true;
  $("save").disabled=$("refreshPhone").disabled=false;
  document.querySelector("main").hidden = false;
  watchWallpaper();
  render();
}).catch(e => {
  $("status").textContent="Unavailable";
  document.querySelector("main").hidden=true;
  $("save").disabled=$("refreshPhone").disabled=true;
  $("status").className="error";
  $("startup").hidden=false;
  $("startup").querySelector("h1").textContent="Couldn’t load your layout";
  $("startup").querySelector("p").textContent=e.message.replace(/[.]$/,"")+". Check that the desktop editor is running, then retry.";
  $("retry").hidden=false;
});

let catalog = [];
function appStatus(text, error = false) {
  $("appStatus").textContent = text;
  $("appStatus").className = error ? "danger" : "";
}
function filterApps() {
  const query = $("appSearch").value.trim().toLowerCase();
  const list = $("appList");
  list.replaceChildren();
  for (const [path,name] of catalog) {
    if (!name.toLowerCase().includes(query)) continue;
    const b = button(list,name,() => {
      $("appBrowse").hidden=$("manualPath").hidden=true;
      $("chosenApp").hidden=$("shortcutDetails").hidden=false;
      $("chosenApp").querySelector("strong").textContent=name;
      $("chosenApp").title=path;
      $("appPath").value = path;
      $("appName").value = name.slice(0,32);
      $("appName").select();
      appStatus("");
    });
    b.type = "button";
    b.title = path;
    b.append(icon("right",false));
  }
  if (!list.childElementCount) list.textContent = "No matches. Try another name or enter a path below.";
}
let draftIcon="", picked="", editingShortcut="";
$("shortcutGroup").replaceChildren(...Array.from($("symbolGroup").options,o=>o.cloneNode(true)));
function draftTarget() {
  return $("appKind").value==="website" ? $("websiteUrl").value.trim() : "";
}
function shortcutSample(key,target) {
  const automatic=automaticIcon(target);
  return navSymbol({type:/^https?:/i.test(target)?"Browser":"Dock",navIcon:key||automatic});
}
function showDraftIcon() {
  $("shortcutSample").replaceChildren(shortcutSample(draftIcon,draftTarget()));
  $("shortcutValue").textContent=draftIcon || automaticIcon(draftTarget()) || "Automatic";
}
function renderShortcutPicker() {
  const target=editingShortcut ? config.added[editingShortcut] : draftTarget();
  $("pickedIcon").textContent=picked || "Automatic";
  symbolGrid($("shortcutIcons"),$("shortcutGroup").value,picked,shortcutSample("",target),"Automatic",key=>{
    picked=key;
    renderShortcutPicker();
  });
}
function pickShortcutIcon(name="") {
  editingShortcut=name;
  picked=name ? (Object.hasOwn(config.shortcutIcons,name)?config.shortcutIcons[name]:"") : draftIcon;
  $("pickerTitle").textContent=name ? "Icon for "+name : "Shortcut icon";
  const target=name ? config.added[name] : draftTarget();
  $("shortcutGroup").value=picked ? symbolGroup(picked) :
    (/^https?:/i.test(target)||(!name && $("appKind").value==="website")?"sites":"");
  renderShortcutPicker();
  $("shortcutPicker").showModal();
  $("shortcutIcons").querySelector('[aria-pressed="true"]')?.scrollIntoView({block:"nearest"});
}
$("chooseIcon").onclick=()=>pickShortcutIcon();

$("shortcutGroup").onchange=renderShortcutPicker;
$("cancelIcon").onclick=()=>$("shortcutPicker").close();
$("applyIcon").onclick=async()=>{
  const name=editingShortcut, key=picked;
  if(!name) {
    draftIcon=key;
    showDraftIcon();
    $("shortcutPicker").close();
    return;
  }
  $("applyIcon").disabled=true;
  try {
    config.added=await request({op:"icon",name,icon:key},false,"/applications");
    if(key) config.shortcutIcons={...config.shortcutIcons,[name]:key};
    else delete config.shortcutIcons[name];
    $("shortcutPicker").close();
    renderApps();
    render();
    appStatus("Updated the icon for "+name+".");
  } catch(e) { $("pickedIcon").textContent=e.message; }
  finally { $("applyIcon").disabled=false; }
};
function renderApps() {
  $("registered").replaceChildren();
  if(!Object.keys(config.added).length) $("registered").append(element("p","","No saved shortcuts yet. Choose App or Website to add one."));
  for (const [name,target] of Object.entries(config.added)) {
    const row = document.createElement("div");
    row.className = "line";
    const label = document.createElement("strong");
    label.textContent = name;
    label.title = target;
    row.append(icon(name),label);
    const change=button(row,"Icon",()=>pickShortcutIcon(name));
    change.setAttribute("aria-label","Change icon for "+name);
    button(row,"Remove",async () => {
      if (deck.pages.some(p => p.dock?.includes(name) || p.tiles.some(t => t.action === name)))
        return appStatus("Remove this app’s tiles and save your layout first.",true);
      try {
        config.added = await request({op:"remove",name},false,"/applications");
        delete config.shortcutIcons[name];
        renderApps();
        render();
        appStatus(name+" removed from ZweiScreen.");
      } catch(e) { appStatus(e.message,true); }
    }).className = "danger";
    $("registered").append(row);
  }
}
$("manageApps").onclick = async () => {
  if (!config) return;
  $("appForm").reset();
  $("appSearch").value="";
  catalog=[];
  setShortcutType("app");
  $("applications").showModal();
  $("appSearch").focus();
  appStatus("");
  $("appList").textContent = "Looking for installed apps…";
  try {
    catalog = Object.entries(await request(undefined,false,"/applications"))
      .sort((a,b) => a[1].localeCompare(b[1]));
    filterApps();
  } catch(e) { $("appList").textContent = e.message; }
};
$("closeApps").onclick = () => $("applications").close();
$("appSearch").oninput = filterApps;
$("appSearch").onkeydown=e=>{
  if(e.key==="Enter") { e.preventDefault(); $("appList").querySelector("button")?.click(); }
};
$("changeApp").onclick=()=>setShortcutType("app");
$("manualPath").ontoggle=()=>{
  if($("appKind").value!=="app" || !$("chosenApp").hidden) return;
  $("appBrowse").hidden=$("manualPath").open;
  $("shortcutDetails").hidden=!$("manualPath").open;
  if($("manualPath").open) $("appPath").focus();
};
function setShortcutType(mode) {
  const web=mode==="website", saved=mode==="saved";
  for(const b of $("appModes").children) b.setAttribute("aria-pressed",String(b.dataset.mode===mode));
  $("registered").hidden=!saved;
  $("appForm").hidden=saved;
  appStatus("");
  if(saved) return;
  if($("appKind").value!==mode || !$("applications").open) {
    draftIcon="";
    $("appName").value="";
    delete $("appName").dataset.custom;
  }
  $("appKind").value=mode;
  $("appFields").hidden=$("appPath").disabled=web;
  $("websiteField").hidden=$("websiteUrl").disabled=!web;
  $("chosenApp").hidden=true;
  $("manualPath").open=$("manualPath").hidden=$("appBrowse").hidden=false;
  $("shortcutDetails").hidden=!web;
  if(web) suggestWebsiteName();
  else $("appPath").value="";
  showDraftIcon();
  $(web?"websiteUrl":"appSearch").focus();
}
for(const b of $("appModes").children) b.onclick=()=>setShortcutType(b.dataset.mode);
function suggestWebsiteName() {
  try {
    const host=new URL(draftTarget()).hostname.replace(/^www[.]/,"");
    $("appName").value=host.slice(0,32);
  } catch { $("appName").value=""; }
}
$("appName").oninput=()=>$("appName").dataset.custom="yes";
$("websiteUrl").oninput=()=>{
  if(!$("appName").dataset.custom || !$("appName").value) suggestWebsiteName();
  showDraftIcon();
};
$("appForm").onsubmit = async e => {
  e.preventDefault();
  const kind = $("appKind").value;
  const name = $("appName").value.trim(), target = $(kind==="website"?"websiteUrl":"appPath").value.trim();
  $("register").disabled = true;
  try {
    const key=draftIcon;
    config.added = await request({op:"add", name, target, kind, icon:key},false,"/applications");
    if(key) config.shortcutIcons={...config.shortcutIcons,[name]:key};
    renderApps();
    render();
    $("applications").close();
    message(name+" added to desktop shortcuts and Dock actions.");
  } catch(error) { appStatus(error.message,true); }
  finally { $("register").disabled = false; }
};

// The collection has its own save cycle. Never put large files or paths in the layout.
function artStatus(text, error = false) {
  $("artStatus").textContent = text;
  $("artStatus").className = error ? "danger" : "";
}
function releasePreviews() {
  for (const media of $("artList").querySelectorAll("video,img")) {
    media.removeAttribute("src");
    if (media.tagName === "VIDEO") media.load();
  }
  $("artList").replaceChildren();
}
// One passive localhost stream for a visible editor. No phone polling or timers.
let wallEvents, lastPhoneRevision;
function stopWatching() {
  wallEvents?.close();
  wallEvents = null;
}
// The bridge wakes the editor on phone color and wallpaper changes.
async function syncPhoneLayout() {
  const baseline=saved;
  try {
    const remote=await request(undefined,false,"/phone-layout");
    if(saved!==baseline || remote.revision===layoutRevision) return;
    const incoming=identifyWidgets(remote.layout);
    if(dirty()) {
      const previous=JSON.parse(baseline);
      const color=incoming.clock?.color;
      const original=previous.clock?.color;
      if(color && color!==original) {
        previous.clock={...previous.clock,color};
        if(JSON.stringify(previous)===JSON.stringify(incoming)) {
          for(const data of [deck,...past.map(entry=>entry.deck),...future.map(entry=>entry.deck)]) {
            if(data.clock?.color===original) data.clock={...data.clock,color};
          }
          saved=JSON.stringify(incoming);
          layoutRevision=remote.revision;
          render();
          return;
        }
      }
      return toast("The phone layout changed. Download your draft or reload the editor.",true);
    }
    deck=incoming;
    saved=JSON.stringify(deck);
    layoutRevision=remote.revision;
    past.length=future.length=0;
    index=Math.min(index,deck.pages.length-1);
    selected=-1;
    render();
  } catch { /* Reconnect or reopening the editor reads the saved layout. */ }
}
function watchWallpaper() {
  if (!deck || document.hidden || wallEvents) return;
  const stream = wallEvents = new EventSource("/wallpaper/events");
  stream.onmessage = event => {
    if (wallEvents !== stream) return;
    syncPhoneLayout();
    const state = JSON.parse(event.data);
    if (!state.revision) {
      if (!$("wall").hasAttribute("data-id")) previewFromPC();
      return;
    }
    if (state.revision === lastPhoneRevision && $("wall").hasAttribute("data-id")) return;
    lastPhoneRevision = state.revision;
    const item = state.source === "plain" ? null : state;
    showWallpaper(item, "Last phone background");
  };
  stream.onerror = () => {
    if (stream.readyState === EventSource.CLOSED && !$("wall").hasAttribute("data-id")) previewFromPC();
  };
}
async function previewFromPC() {
  try {
    const data = await request(undefined,false,"/art");
    if (!$("wall").hasAttribute("data-id")) showPCWallpaper(data);
  } catch { toast("Background preview unavailable.",true); }
}
document.addEventListener("visibilitychange",()=>document.hidden ? stopWatching() : watchWallpaper());
window.addEventListener("pagehide",stopWatching);
window.addEventListener("pageshow",watchWallpaper);
function showPCWallpaper(data) {
  showWallpaper(data.items.find(file => file.id === data.active.background?.id), "PC background");
}
function showWallpaper(item, label) {
  const wall = $("wall");
  $("wallSource").replaceChildren(icon("Media"),document.createTextNode(item?label:"Plain background"));
  const id = item?.source === "still" ? item.revision : item?.id || "";
  if (wall.dataset.id === id) return;
  wall.dataset.id = id;
  const previous = wall.querySelector("video");
  if (previous) {
    previous.removeAttribute("src");
    previous.load();
  }
  wall.replaceChildren();
  if (!item) return;
  const video = item.mime === "video/mp4";
  const view = document.createElement(video ? "video" : "img");
  if (video) {
    view.preload = "metadata";
    view.muted = true;
    view.playsInline = true;
  } else {
    view.alt = "";
    view.decoding = "async";
  }
  view.onerror = () => {
    if (wall.firstChild !== view) return;
    view.remove();
    delete wall.dataset.id;
    toast("This background couldn’t be previewed in the browser.",true);
  };
  wall.append(view);
  view.src = item.source === "still" ? "/wallpaper/"+id : "/preview/"+id+(video ? "#t=0.01" : "");
}
function stagedItem(data) {
  return data.items.find(item=>item.id===data.active.media?.id) ||
    data.items.find(item=>item.targets.media) || null;
}
// The PC preview shows the same staged file in every media tile. Decode a
// single still for MP4 previews and release the video even on repeated edits.
let moviePoster;
function previewFrameFor(id) {
  if(moviePoster?.id===id) return moviePoster.frame;
  moviePoster?.cancel();
  const video=document.createElement("video");
  let finish;
  const frame=new Promise(resolve=>{finish=resolve;});
  function done(canvas) {
    video.onloadeddata=video.onerror=null;
    video.removeAttribute("src");
    video.load();
    finish(canvas);
  }
  moviePoster={id,frame,cancel:()=>done(null)};
  video.onloadeddata=()=>{
    const canvas=document.createElement("canvas");
    const scale=Math.min(1,960/Math.max(video.videoWidth,video.videoHeight));
    canvas.width=Math.max(1,Math.round(video.videoWidth*scale));
    canvas.height=Math.max(1,Math.round(video.videoHeight*scale));
    canvas.getContext("2d").drawImage(video,0,0,canvas.width,canvas.height);
    done(canvas);
  };
  video.onerror=()=>done(null);
  video.muted=true;
  video.preload="auto";
  video.src="/preview/"+id+"#t=0.01";
  return frame;
}
async function previewMedia(button) {
  if(stagedMedia===undefined) {
    mediaRequest ??= request(undefined,false,"/art").then(stagedItem).catch(()=>null);
    const result=await mediaRequest;
    if(stagedMedia===undefined) stagedMedia=result;
  }
  if(!button.isConnected) return;
  button.querySelector(".mediaPreview")?.remove();
  if(!stagedMedia) return;
  const video=stagedMedia.mime==="video/mp4";
  const id=stagedMedia.id;
  const preview=element(video?"canvas":"img","mediaPreview");
  if(video) {
    const poster=await previewFrameFor(id);
    if(!poster || !button.isConnected || id!==stagedMedia?.id) return;
    const scale=Math.min(1,Math.max(button.clientWidth/poster.width,button.clientHeight/poster.height)*
      (window.devicePixelRatio || 1)*(button.frameData.crops?.[id]?.zoom || 1));
    preview.width=Math.max(1,Math.round(poster.width*scale));
    preview.height=Math.max(1,Math.round(poster.height*scale));
    preview.getContext("2d").drawImage(poster,0,0,preview.width,preview.height);
  } else {
    preview.alt="";
    preview.onerror=()=>preview.remove();
    preview.src="/preview/"+id;
  }
  const crop=button.frameData.crops?.[id];
  if(crop && !crop.reset) applyCrop(preview,crop);
  button.querySelector(".tileContent").prepend(preview);
}
function showCollection(data) {
  stagedMedia=stagedItem(data);
  if(moviePoster && moviePoster.id!==stagedMedia?.id) {
    moviePoster.cancel();
    moviePoster=null;
  }
  document.querySelectorAll(".mediaTile").forEach(previewMedia);
  releasePreviews();
  const label = kind => {
    const selected = data.active[kind];
    if (!selected) return "Keep phone selection";
    return selected.id ? data.items.find(item => item.id === selected.id)?.name : "Plain";
  };
  $("artSummary").textContent = "Background · "+label("background")+"    /    Media · "+label("media");
  if (!data.items.length) $("artList").textContent = "Files added from this PC will appear here.";
  for (const item of [...data.items].reverse()) {
    const row = document.createElement("div");
    row.className = "artItem";
    const title = document.createElement("strong");
    title.textContent = item.name;
    const info = document.createElement("small");
    info.textContent = Object.keys(item.targets).join(" + ")+" · "+(item.size/1048576).toLocaleString(undefined,{maximumFractionDigits:2})+" MiB";
    row.append(title,info);
    const actions = document.createElement("div");
    actions.className = "artButtons";
    const preview = button(actions,"Preview",() => {
      const old = row.querySelector("img,video");
      if (old) { old.remove(); preview.textContent = "Preview"; return; }
      const video = item.mime === "video/mp4";
      const view = document.createElement(video ? "video" : "img");
      if (video) { view.controls = true; view.muted = true; view.preload = "metadata"; }
      else view.alt = item.name;
      view.src = "/preview/"+item.id;
      row.append(view);
      preview.textContent = "Hide preview";
    });
    button(actions,"Set background",() => artChange("select",item.id,"background"));
    button(actions,"Show in Media",() => artChange("select",item.id,"media"));
    button(actions,"Remove",() => {
      confirmAction("Remove "+item.name+"?","Only the PC collection copy will be removed. Original files and phone copies will stay.","Remove",()=>artChange("remove",item.id));
    }).className = "danger";
    row.append(actions);
    $("artList").append(row);
  }
}
async function artChange(op,id,kind) {
  $("artControls").disabled = true;
  try {
    const data = await request(op ? {op,id,kind} : undefined,false,"/art");
    if (op==="plain" || (op==="select" && kind==="background") ||
        (op==="remove" && id===$("wall").dataset.id)) showPCWallpaper(data);
    showCollection(data);
    artStatus(op ? "Saved on PC. Click Refresh phone to apply." : "");
  } catch (e) { artStatus(e.message,true); }
  finally { $("artControls").disabled = false; }
}
$("openArt").onclick = () => {
  $("artDialog").showModal();
  artStatus("Loading PC collection…");
  artChange();
};
$("closeArt").onclick = () => $("artDialog").close();
$("artDialog").onclose = releasePreviews;
$("plainArt").onclick = () => artChange("plain","","background");
$("chooseArt").onclick = () => $("artFiles").click();
$("artFiles").onchange = async event => {
  const files = Array.from(event.target.files);
  event.target.value = "";
  if (!files.length) return;
  $("artControls").disabled = true;
  let count = 0;
  try {
    for (const file of files) {
      if (!file.size || file.size > 1073741824) throw Error(file.name+" must be between 1 byte and 1 GiB.");
      artStatus("Adding "+(count+1)+" of "+files.length+" · "+file.name);
      const response = await fetch("/art", {method:"POST",body:file,headers:{
        "X-Zwei-Editor":"1","X-Art-Name":encodeURIComponent(file.name),
        "X-Art-Kind":$("artKind").value,"X-Art-Select":count===0 && $("artSelect").checked ? "1":"0"
      }});
      const data = await response.json();
      if (!response.ok) throw Error(data);
      if (!count && $("artSelect").checked && $("artKind").value!=="media") showPCWallpaper(data);
      count++;
      showCollection(data);
    }
    artStatus("Saved on PC. Click Refresh phone to apply.");
  } catch (error) { artStatus(count+" of "+files.length+" saved. "+error.message,true); }
  finally { $("artControls").disabled = false; }
};

function applyCrop(view,crop) {
  const point=crop.x*100+"% "+crop.y*100+"%";
  Object.assign(view.style,{objectFit:"cover",objectPosition:point,transformOrigin:point,
    transform:"scale("+crop.zoom+")"});
}

async function openCrop(node) {
  const source=node?.querySelector(".mediaPreview");
  if(!source || !stagedMedia) return toast("Add a file to the PC media library or hold the media on your phone.",true);
  const id=stagedMedia.id, dialog=$("cropDialog"), frame=$("cropFrame");
  const ratio=source.clientWidth/source.clientHeight;
  const view=source.cloneNode();
  if(view.tagName==="CANVAS") {
    const poster=await previewFrameFor(id);
    if(!poster || id!==stagedMedia?.id) return;
    view.width=poster.width;
    view.height=poster.height;
    view.getContext("2d").drawImage(poster,0,0);
  }
  view.removeAttribute("style");
  frame.style.aspectRatio=String(ratio);
  frame.style.width="min(100%, "+ratio*46+"dvh)";
  frame.replaceChildren(view);
  const widget=node.frameData;
  const initial=widget.crops?.[id];
  const center={x:.5,y:.5,zoom:1};
  let draft=initial && !initial.reset ? {...initial} : null;
  function draw() {
    const crop=draft??center;
    $("cropZoom").value=Math.round((crop.zoom-1)*25);
    showRange($("cropZoom"));
    $("cropAmount").textContent=$("cropZoom").value+"%";
    applyCrop(view,crop);
    if(!draft && node.classList.contains("fitMedia")) view.style.objectFit="contain";
  }
  function adjust(dx,dy,zoom) {
    const aspect=(view.naturalWidth||view.width)/(view.naturalHeight||view.height);
    if(!Number.isFinite(aspect) || !aspect) return;
    const w=frame.clientWidth,h=frame.clientHeight,prev=draft??center;
    function position(value,delta,base,size) {
      const overflow=base*zoom-size;
      if(overflow<.01) return .5;
      const shift=(value-.5)*(base*prev.zoom-size)*zoom/prev.zoom;
      return Math.max(0,Math.min(1,.5+(shift-delta)/overflow));
    }
    draft={x:position(prev.x,dx,Math.max(w,h*aspect),w),
      y:position(prev.y,dy,Math.max(h,w/aspect),h),zoom};
    draw();
  }
  frame.onkeydown=e=>{
    const shift={ArrowLeft:[-5,0],ArrowRight:[5,0],ArrowUp:[0,-5],ArrowDown:[0,5]}[e.key];
    if(shift) { e.preventDefault(); adjust(...shift,draft?.zoom??1); }
  };
  frame.onpointerdown=e=>{
    if(!e.isPrimary || e.button!==0) return;
    frame.setPointerCapture(e.pointerId);
    let x=e.clientX,y=e.clientY;
    frame.onpointermove=m=>{
      if(m.pointerId!==e.pointerId) return;
      adjust(m.clientX-x,m.clientY-y,draft?.zoom??1);
      x=m.clientX;y=m.clientY;
    };
  };
  frame.onlostpointercapture=()=>frame.onpointermove=null;
  $("cropZoom").oninput=e=>adjust(0,0,1+e.target.valueAsNumber/25);
  $("cropReset").onclick=()=>{draft=null;draw();};
  $("cropCancel").onclick=()=>dialog.close();
  $("cropApply").onclick=()=>{
    dialog.close();
    edit(()=>{
      widget.crops??={};
      widget.crops[id]={...(draft??{reset:true}),revision:crypto.randomUUID().replaceAll("-","")};
    });
  };
  dialog.onclose=()=>frame.replaceChildren();
  draw();
  dialog.showModal();
}
