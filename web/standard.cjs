module.exports=(patch,read)=>{
 patch("function render() {","function render() { if(tab===0&&editing)return paintHome();");
 patch("function choose(key, source) {","function choose(key, source) { if(tab===0&&editing){selected=selected.includes(key)?[]:[key];return paintHome()}");
 patch("const items = layout().items;", "const items = tab===0?homeDraft:layout().items;");
 patch("let a = layout().items,", "let a = tab===0?homeDraft:layout().items,");
 patch("showShelf();\n  document.querySelectorAll(","tab===0?paintHome():showShelf();\n  document.querySelectorAll(");
 patch('if (e.type === "pointercancel") layout().items = held.original;', 'if(tab===0){held.clone.remove();if(e.type==="pointercancel"){homeDraft=held.original;paintHome()}else{selected=[held.key];persistHome(homeDraft.some(x=>x.key===held.key&&x.ids))}held=null;return}if (e.type === "pointercancel") layout().items = held.original;');
 patch('<div class="panorama"><h1>Reading room</h1></div>', '<h1>Reading</h1>');
 patch("upgradeLibrary(db,bundledCatalog);",read("starter.js")+"\nupgradeLibrary(db,bundledCatalog);");
 patch("function webRoom(){",["standard.js","sources.js","documents.js","opening.js","living.js"].map(read).join("\n")+"\nfunction webRoom(){");
 patch("let a = units(list),","let a = tab===0?homeSlots(list):units(list),");
 patch("if (space + w > max)", "if (space && space + w + reserveDecor(a,x) > max)");
 patch('studio.includes(x.d) ? \'<img class=studioItem draggable=false src="\'+studioURL(x.d)+\'">\' : esc(x.d)','studio.includes(x.d)?studioArt(x):esc(x.d)');
 patch('if (tab === 0) filter = db.chosen || "";','if(tab===0&&key.startsWith("home-"))return openAccent(source,key); if (tab === 0) filter = db.chosen || "";');
 patch("if(studio.includes(x.d))return inspectStudio(source,x.d);","if(studio.includes(x.d))return inspectAccent(source,x);");
 patch('a.push({ key: uid(), d, size: 54 })','a.push({key:uid(),d,size:decorSize(d),leftSide:addingLeft})');
 patch('    "Settings",\n    `<button data-install','    "Settings",\n    `${standardSettings()}<button data-install');
 patch('function dismissSheet() { if($("#spreadView"))return $(".spreadExit").click();','function dismissSheet() { if($("#spreadView"))return $(".spreadExit").click();if($("#leaf")?.streamClose)return $("#leaf").streamClose();');
 patch('  $("#editLeaf").onclick = () => openPaper(b, true);','  $("#editLeaf").onclick = () => openPaper(b, true);if(b.online)$("#editLeaf").hidden=true;');
 patch('  let pendingFrame;',read("stream.js")+"\n  let pendingFrame;");
 patch('    $("#folioNumber").textContent = index + 1 + " / " + count;', '    $("#folioNumber").textContent = index + 1 + " / " + count+(b.online&&!b.online.done?" loaded":"");leaf.pullMore?.();');
 patch('  if (b.paperText || !b.offlineText','  if(b.documentKey)return openDocument(b);if (b.paperText || !b.offlineText');
 patch('function purge(ids) {','function purge(ids) { for(const id of ids){const b=find(id);if(b?.documentKey)documentFile(b.documentKey,null);if(b?.offlineText)archiveStore(b.textKey||id,null)}');
 patch('][tab](); syncHome();','][tab](); syncHome();standardTab();');
 patch('if(page&&b.rememberLight','if(page&&db.light&&b.rememberLight');

};
