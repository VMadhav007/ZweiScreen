"use strict";
const $ = id => document.getElementById(id);
const colors = {Mint:"#56d6ad", Blue:"#78acff", Coral:"#ff8276", Gold:"#ffc665"};
const sample = {Time:new Date().toLocaleTimeString([],{hour:"2-digit",minute:"2-digit",hour12:false}),Date:new Date().toLocaleDateString(undefined,{weekday:"short",day:"numeric",month:"short"}),CPU:"34%",RAM:"61%","Now playing":"Track title"};
let config, deck, saved, index = 0, selected = -1, drag;
const past = [], future = [];
const paths = {
  Dock:"M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z",
  Grid:"M3 4h11v8H3z M18 4h3v8h-3z M3 16h5v4H3z M12 16h9v4h-9z",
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
function icon(name) {
  const ns="http://www.w3.org/2000/svg";
  const svg=document.createElementNS(ns,"svg"), path=document.createElementNS(ns,"path");
  svg.setAttribute("viewBox","0 0 24 24");
  svg.setAttribute("aria-hidden","true");
  const key=({"Task Manager":"Metrics",Time:"Clock","Now playing":"Music"})[name] || name;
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
let initialTheme="dark";
try { initialTheme=localStorage.getItem("zwei-theme") || "dark"; } catch {}
setTheme(initialTheme);
$("theme").onclick=()=>setTheme(document.documentElement.dataset.theme==="dark"?"light":"dark");

const page = () => deck.pages[index];
const tile = () => page().tiles[selected];
const snapshot = () => structuredClone({deck,index,selected});
const dirty = () => JSON.stringify(deck) !== saved;
function message(text, error = false) {
  if(deck) { toast(text,error); return; }
  $("status").textContent = text;
  $("status").className = error ? "error" : "";
}
async function request(data, validate = false, path = "/layout") {
  const headers = {"X-Zwei-Editor":"1", "X-Validate":validate ? "1":"0"};
  const response = await fetch(path, data === undefined ? {headers} :
    {method:"POST", headers:{...headers,"Content-Type":"application/json"}, body:JSON.stringify(data)});
  const result = await response.json();
  if (!response.ok) throw Error(result);
  return result;
}
function edit(change) {
  past.push(snapshot());
  if (past.length > 80) past.shift();
  future.length = 0;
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
    if (drag && accepts(drag)) drop(drag);
    drag = null;
  };
}
function fits(t, ignore = -1) {
  return t.x >= 0 && t.y >= 0 && t.x+t.w <= 6 && t.y+t.h <= 3 &&
    page().tiles.every((o,i) => i === ignore || t.x+t.w <= o.x || t.y+t.h <= o.y ||
      o.x+o.w <= t.x || o.y+o.h <= t.y);
}
function place(data, x, y) {
  const i = data.tile ?? -1;
  const t = i >= 0 ? {...page().tiles[i]} :
    {action:data.action, label:"", w:1,h:1,color:"Mint"};
  const spots = Array.from({length:18},(_,j) => ({x:j%6,y:Math.floor(j/6)}));
  const pos = x === undefined ? spots.find(p => fits({...t,...p},i)) : {x,y};
  if (!pos || !fits({...t,...pos},i)) return message("That widget needs more free space.",true);
  edit(() => {
    selected = i < 0 ? page().tiles.length : i;
    page().tiles[selected] = {...t,...pos};
  });
}
function move(from,to) {
  if (to < 0 || to >= deck.pages.length || from === to) return;
  edit(() => {
    deck.pages.splice(to,0,deck.pages.splice(from,1)[0]);
    index = to;
    selected = -1;
  });
}
function select(i) { index = i; selected = -1; render(); }
function addPage(copy) {
  if (deck.pages.length >= 16) return message("The deck holds up to 16 pages.",true);
  const p = copy ? structuredClone(page()) : {type:"Grid",name:"Custom",tiles:[]};
  p.visible = deck.pages.filter(p => p.visible).length < 8;
  edit(() => { deck.pages.splice(++index,0,p); selected = -1; });
  if (!p.visible) message("Added as hidden. Hide another page to show this one.",true);
  $("name").select();
  if(matchMedia("(max-width:960px)").matches) $("name").scrollIntoView({block:"center"});
}
const inks=["#b9a3ff","#62b8ff","#57dfde","#ffd277","#62e699","#a0abff","#ff99b6","#74c7ff","#ffd58a","#ff8585","#c5a2ff","#c1d2ea"];
function element(tag,cls,text) {
  const node=document.createElement(tag);
  node.className=cls;
  if(text!==undefined) node.textContent=text;
  return node;
}
function preview(p) {
  const scene=element("div","native "+p.type.toLowerCase());
  $("canvas").append(scene);
  if(p.type==="Dock") {
    for(const [i,name] of [...Object.keys(config.added),...config.shortcuts].slice(0,12).entries()) {
      const key=element("div","appKey");
      key.style.setProperty("--ink",inks[i]);
      key.append(icon(name),element("span","",name));
      scene.append(key);
    }
  } else if(p.type==="Clock") {
    scene.append(element("span","date",new Date().toLocaleDateString(undefined,{weekday:"long",month:"long",day:"numeric"})),
      element("b","time",new Date().toLocaleTimeString([],{hour:"2-digit",minute:"2-digit",hour12:false})));
  } else if(p.type==="Music") {
    const record=element("div","record"), song=element("div","song");
    const controls=element("div","playback");
    controls.append(icon("Previous"),icon("Play / Pause"),icon("Next"));
    song.append(element("small","","NOW PLAYING"),element("b","","Desktop audio"),element("div","timeline"),controls);
    scene.append(record,song);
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
function libraryTab(shortcuts) {
  $("shortcutTab").setAttribute("aria-pressed",String(shortcuts));
  $("widgetTab").setAttribute("aria-pressed",String(!shortcuts));
  $("widgets").hidden=shortcuts;
  $("shortcutPanel").hidden=$("addApp").hidden=!shortcuts;
}
$("widgetTab").onclick=()=>libraryTab(false);
$("shortcutTab").onclick=()=>libraryTab(true);
function filterShortcuts() {
  const q=$("filter").value.trim().toLowerCase();
  let shown=0;
  for(const node of document.querySelectorAll("#shortcutPanel button")) {
    node.hidden=!node.textContent.toLowerCase().includes(q);
    if(!node.hidden) shown++;
  }
  $("emptySearch").hidden=shown!==0;
}
$("filter").oninput=filterShortcuts;
$("deselect").onclick=()=>{selected=-1;render();};
$("expand").onclick=()=>{
  const full=document.body.classList.toggle("expanded");
  $("expand").replaceChildren(icon(full?"collapse":"expand"));
  $("expand").title=full?"Exit preview (Esc)":"Expand preview";
  $("expand").setAttribute("aria-label",$("expand").title);
};
document.addEventListener("keydown",e=>{
  if (!deck || document.querySelector("dialog[open]")) return;
  if(e.target.matches("input,select,textarea")) {
    if((e.ctrlKey||e.metaKey) && e.key.toLowerCase()==="s") {
      e.preventDefault();
      e.target.blur();
      $("save").click();
    } else if(e.key==="Enter" && e.target.matches("#label,#name")) e.target.blur();
    return;
  }
  const key=e.key.toLowerCase();
  if(e.ctrlKey||e.metaKey) {
    const id=key==="s"?"save":key==="z"?(e.shiftKey?"redo":"undo"):key==="y"?"redo":null;
    if(id) { e.preventDefault(); $(id).click(); }
  } else if(key==="escape") {
    if(document.body.classList.contains("expanded")) $("expand").click();
    else $("deselect").click();
  } else if(tile() && key==="delete") $("deleteTile").click();
  else if(tile() && key.startsWith("arrow")) {
    e.preventDefault();
    place({tile:selected},tile().x+(key==="arrowright")-(key==="arrowleft"),tile().y+(key==="arrowdown")-(key==="arrowup"));
  }
});
for(const [name,hex] of Object.entries(colors)) {
  const swatch=button($("swatches"),"",()=>{ $("color").value=name; $("color").dispatchEvent(new Event("change")); });
  swatch.title=name;
  swatch.setAttribute("aria-label",name);
  swatch.style.setProperty("--swatch",hex);
}
let noticeTimer;
function toast(text,error=false) {
  clearTimeout(noticeTimer);
  $("notice").hidden=false;
  $("notice").textContent=text;
  $("notice").className=error?"error":"";
  noticeTimer=setTimeout(()=>$("notice").hidden=true,4500);
}

function render() {
  const p = page(), grid = p.type === "Grid";

  $("count").textContent=deck.pages.filter(p=>p.visible).length+" / 8";
  $("position").textContent=(index+1)+" of "+deck.pages.length;
  $("mode").replaceChildren(icon("phone"),document.createTextNode("Landscape"));
  $("badge").textContent=grid?"6 × 3 grid":"Built-in";
  $("previewNote").textContent=grid?p.tiles.reduce((n,t)=>n+t.w*t.h,0)+" / 18 cells used":"Illustrative preview";
  $("stage").classList.toggle("gridStage",grid);
  $("undo").disabled = !past.length;
  $("redo").disabled = !future.length;
  $("up").disabled = index === 0;
  $("down").disabled = index === deck.pages.length-1;
  $("name").value = $("title").textContent = p.name;
  $("visible").checked = p.visible;
  $("visible").disabled = p.visible && deck.pages.filter(p=>p.visible).length===1;
  $("library").hidden = $("gridActions").hidden = !grid;
  const selecting = $("inspector").hidden && !!tile();
  $("inspector").hidden = !tile();
  if(selecting) document.querySelector(".properties").scrollTop=0;
  for (const id of ["pages","nav","canvas"]) $(id).replaceChildren();
  deck.pages.forEach((item,i) => {
    const b = button($("pages"),"",() => select(i));
    b.append(icon(item.type),element("span","",item.name));
    b.title=item.name+(item.visible?"":" (hidden)");
    b.setAttribute("aria-current",i===index?"page":"false");
    const tag = document.createElement("small");
    tag.append(icon(item.visible?"grip":"hidden"));
    b.append(tag);
    draggable(b,{page:i});
    target(b,d => "page" in d,d => move(d.page,i));
    if (i === index) b.className = "current";
    if(item.visible) {
      const nav=button($("nav"),"",()=>select(i));
      nav.append(icon(item.type),element("span","",item.name));
      nav.className=b.className;
      nav.title=item.name;
    }
  });
  if(matchMedia("(max-width:760px)").matches) {
    const rail=$("pages"), current=rail.querySelector(".current");
    const delta=current.getBoundingClientRect().left-rail.getBoundingClientRect().left;
    if(delta<0 || delta+current.offsetWidth>rail.clientWidth)
      rail.scrollLeft += delta-(rail.clientWidth-current.offsetWidth)/2;
  }
  const canvas = $("canvas");
  $("hint").replaceChildren(icon("info"));
  if (!grid) {
    preview(p);
    $("hint").append(element("span","","Built-in pages have fixed controls."));
    button($("hint"),"Create a custom grid",addGrid);
  } else {
    $("hint").append(element("span","",tile()?"Move with arrow keys or select an empty cell. Esc to deselect.":"Click a widget below or drag it onto the grid."));
    for (let j=0;j<18;j++) {
      const cell = document.createElement("button");
      const x = j%6, y = Math.floor(j/6);
      cell.className = "cell";
      cell.style.gridArea = (y+1)+" / "+(x+1);
      cell.setAttribute("aria-label",(tile()?"Move here":"Add widget")+" · Column "+(x+1)+", row "+(y+1));
      cell.tabIndex=tile()?0:-1;
      cell.onclick = () => {
        if(tile()) place({tile:selected},x,y);
        else {
          const pick=$("pick");
          pick.replaceChildren();
          const top=element("div","line");
          top.append(element("h2","","Add widget"));
          button(top,"Close",()=>pick.close());
          pick.append(top);
          for (const actions of [config.widgets,[...Object.keys(config.added),...config.shortcuts]]) {
            const group=element("div","palette");
            for(const action of actions) button(group,action,()=>{pick.close();place({action},x,y);}).prepend(icon(action));
            pick.append(group);
          }
          pick.showModal();
        }
      };
      target(cell,d => !("page" in d),d => place(d,x,y));
      canvas.append(cell);
    }
    p.tiles.forEach((t,i) => {
      const b = button(canvas,t.label || t.action,() => { selected = i; render(); });
      b.className = "tile"+(selected === i ? " selected" : "");
      b.style.gridArea = [t.y+1,t.x+1,t.y+t.h+1,t.x+t.w+1].join("/");
      b.style.setProperty("--accent",colors[t.color]);
      const val = document.createElement("b");
      if(["Time","Date","CPU","RAM","Now playing"].includes(t.action)) val.textContent=sample[t.action];
      else val.append(icon(t.action));
      for(let y=t.y;y<t.y+t.h;y++) for(let x=t.x;x<t.x+t.w;x++) canvas.children[y*6+x].hidden=true;
      b.prepend(val);
      draggable(b,{tile:i});
    });
    if (tile()) {
      $("action").replaceChildren(icon(tile().action),document.createTextNode(tile().action));
      button($("hint"),"Edit widget",() => {
        if (document.body.classList.contains("expanded")) $("expand").click();
        $("inspector").scrollIntoView({block:"start"});
        $("label").focus({preventScroll:true});
      }).className="editWidget";
      for(const swatch of $("swatches").children) swatch.setAttribute("aria-pressed",String(swatch.title===tile().color));
      $("label").placeholder = tile().action;
      for (const key of ["w","h","label","color"]) $(key).value = tile()[key];
    }
  }
  $("status").className=dirty()?"pending":"";
  $("status").textContent=dirty()?"Unsaved changes":"Saved on PC";
}
function replace(data) {
  edit(() => { deck = structuredClone(data); index = 0; selected = -1; });
}
function addGrid() { if(document.body.classList.contains("expanded")) $("expand").click(); addPage(false); }
$("add").onclick = addGrid;
$("duplicate").onclick = () => addPage(true);
$("remove").onclick = () => {
  if (deck.pages.length === 1 || (page().visible && deck.pages.filter(p=>p.visible).length===1))
    return message("Keep at least one page visible.",true);
  edit(() => { deck.pages.splice(index,1); index = Math.max(0,index-1); selected = -1; });
};
$("reset").onclick = () => { if(confirm("Restore the six original pages? You can undo this before leaving the editor.")) replace(config.defaults); };
$("up").onclick = () => move(index,index-1);
$("down").onclick = () => move(index,index+1);
$("visible").onchange = e => {
  if(e.target.checked && deck.pages.filter(p=>p.visible).length>=8) {
    e.target.checked=false;
    return message("Hide another page first. The phone can show up to eight.",true);
  }
  edit(() => page().visible = e.target.checked);
};
$("name").onchange = e => edit(() => page().name = e.target.value.trim() || page().type);
$("deleteTile").onclick = () => edit(() => { page().tiles.splice(selected,1); selected = -1; });
for (const k of ["w","h","color","label"]) {
  for (let n=1;n<=({w:6,h:3}[k] || 0);n++) $(k).add(new Option(n,n));
  $(k).onchange = e => {
    const val = ["w","h"].includes(k) ? +e.target.value : e.target.value;
    if (!fits({...tile(),[k]:val},selected)) {
      e.target.value = tile()[k];
      return message("That size overlaps another widget or leaves the grid.",true);
    }
    edit(() => tile()[k] = val);
  };
}
$("undo").onclick = () => restore(past,future);
$("redo").onclick = () => restore(future,past);
$("save").onclick = async () => {
  if (!deck) return;
  $("save").disabled = true;
  try {
    saved = JSON.stringify(await request(deck));
    render();
    toast("Saved on PC. Tap ⋯ → Refresh on your phone.");
  } catch(e) { message(e.message,true); }
  finally { $("save").disabled = false; }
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
    if (file.size > 131072) throw Error("File too large.");
    replace(await request(JSON.parse(await file.text()),true));
  } catch(error) { message(error.message,true); }
  finally { e.target.value = ""; }
};
window.onbeforeunload = e => { if (deck && dirty()) { e.preventDefault(); e.returnValue = ""; } };
request().then(data => {
  config = data;
  deck = data.layout;
  saved = JSON.stringify(deck);
  for (const id of ["widgets","shortcuts"]) for (const action of data[id]) {
    const b = button($(id),action,() => place({action}));
    b.prepend(icon(action));
    draggable(b,{action});
  }
  renderApps();
  document.querySelector("main").hidden = false;
  watchWallpaper();
  render();
}).catch(e => message(e.message,true));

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
      $("appPath").value = path;
      $("appName").value = name.slice(0,32);
      $("appName").select();
      appStatus("");
    });
    b.type = "button";
    b.title = path;
    const source = document.createElement("small");
    source.textContent = path;
    b.append(source);
  }
  if (!list.childElementCount) list.textContent = "No matches. Enter the application path below.";
}
function renderApps() {
  $("customShortcuts").replaceChildren();
  $("registered").replaceChildren();
  for (const [name,target] of Object.entries(config.added)) {
    const b = button($("customShortcuts"),name,() => place({action:name}));
    b.prepend(icon(name));
    draggable(b,{action:name});
    b.title = target;
    const row = document.createElement("div");
    row.className = "line";
    const label = document.createElement("strong");
    label.textContent = name;
    label.title = target;
    row.append(label);
    button(row,"Remove",async () => {
      if (deck.pages.some(p => p.tiles.some(t => t.action === name)))
        return appStatus("Remove this app’s tiles and save your layout first.",true);
      try {
        config.added = await request({op:"remove",name},false,"/applications");
        renderApps();
        render();
        appStatus(name+" removed from ZweiScreen.");
      } catch(e) { appStatus(e.message,true); }
    }).className = "danger";
    $("registered").append(row);
  }
}
$("manageApps").onclick = $("addApp").onclick = async () => {
  if (!config) return;
  $("appForm").reset();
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
$("appForm").onsubmit = async e => {
  e.preventDefault();
  const name = $("appName").value.trim(), target = $("appPath").value.trim();
  $("register").disabled = true;
  try {
    config.added = await request({op:"add", name, target},false,"/applications");
    renderApps();
    render();
    $("filter").value=""; filterShortcuts(); libraryTab(true);
    $("applications").close();
    message(name+" added to the Dock and Desktop shortcuts. "+(dirty() ? "You still have unsaved layout changes." : ""));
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
function watchWallpaper() {
  if (!deck || document.hidden || wallEvents) return;
  const stream = wallEvents = new EventSource("/wallpaper/events");
  stream.onmessage = event => {
    if (wallEvents !== stream) return;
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
  $("wallSource").textContent = label;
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
function showCollection(data) {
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
      if (confirm("Remove "+item.name+" from the PC collection? Original files and existing phone copies will stay.")) artChange("remove",item.id);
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
    artStatus(op ? "Saved on PC. Tap ⋯ → Refresh on your phone." : "");
  } catch (e) { artStatus(e.message,true); }
  finally { $("artControls").disabled = false; }
}
$("openArt").onclick = () => {
  $("artDialog").showModal();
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
    artStatus("Saved on PC. Tap ⋯ → Refresh in ZweiScreen 1.2.0 or newer.");
  } catch (error) { artStatus(count+" of "+files.length+" saved. "+error.message,true); }
  finally { $("artControls").disabled = false; }
};
