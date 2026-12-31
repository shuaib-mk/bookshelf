package app.q04ti.shelf.compose

import org.json.JSONArray
import org.json.JSONObject

internal const val shelfWidthLimit=760
internal val defaultShelfFinish=ShelfFinish("",100,50,preset=1)
internal fun starterLibrary(data:JSONObject):JSONObject{
 val order=listOf(158,105,161,1342,141,121,1260,768,174,84,345,43,209,
 120,74,76,521,215,829,2701,11,16,113,236,55,45,514,
 1661,2852,244,35,36,5230,159,46,1400,730,766,98,1184,1257,135,
 1399,2600,2554,28054,996,2265,205,60)
 val colors=listOf("#284E46","#6F3434","#233D59","#865132","#384D41","#542E42","#3A4953","#976A33")
 val patterns=listOf(0,7,0,1,3,0,2,8,0,6,4,0)
 val books=data.getJSONArray("books").objects().map{b->
 val i=order.indexOf(b.optInt("archiveId"))
 if(i<0)b else {
 // Horizontal stacks turn spines clockwise, so their type must run bottom to top.
 val style=when(b.optInt("archiveId")){
  174,43->0
  84->3
  345->5
  else->patterns[i%patterns.size]
 }
 val material=when(style){0->"Leather";1,6->"Paper";3,8->"Linen";else->"Cloth"}
 b.with("jacketStyle" to style,"color" to colors[i%colors.size],"spineMaterial" to material)
 }
 }
 val display=books.sortedBy{order.indexOf(it.optInt("archiveId")).let{i->if(i<0)Int.MAX_VALUE else i}}
 val items=JSONArray()
 val accents=mapOf(6 to ("pothos" to 100),13 to ("clock" to 95),17 to ("globe" to 85),
 26 to ("bust" to 93),38 to ("camera" to 82),45 to ("cat" to 88))
 // Keep the Gothic quartet together, even if a future catalog omits a title.
 val quartet=display.filter{it.optInt("archiveId") in setOf(174,84,345,43)}
 display.forEachIndexed{i,b->
 accents[i]?.let{(kind,size)->items.put(Slot("studio-$kind",decor="studio:$kind",size=size).json())}
 if(quartet.size>1 && b in quartet){
  if(b===quartet.first())items.put(Slot("gothic-stack",quartet.map{it.id()}).json())
 }else items.put(Slot(b.id(),listOf(b.id()),face=b.optInt("archiveId") in setOf(11,1342,1661,1400,2600)).json())
 }
 return data.with("books" to JSONArray(books),
 "layouts" to JSONObject().put("All books",JSONObject().put("items",items).put("starterCount",items.length())),
 "homeDecor" to JSONArray(listOf("studio:fern","")),
 "shelfFinishes" to JSONObject().put("",defaultShelfFinish.json()))
}

// Choose breaks for the entire starter shelf so the last row isn't left with a lone book.
internal fun balanceStarter(items:List<Slot>,books:Map<String,JSONObject>,edge:Float):List<Slot>{
 if(items.size !in 2..80 || items.any{it.rowStart||it.isStop||it.atRight||it.placement>=0f})return items
 val widths=items.map{it.widthOf(books[it.ids.firstOrNull()])}
 val cost=FloatArray(items.size+1)
 val next=IntArray(items.size)
 for(i in items.indices.reversed()){
  cost[i]=Float.POSITIVE_INFINITY
  var end=22f
  var covers=0
  var decor=0
  var run=0
  var singles=0
  for(j in i..items.lastIndex){
   end+=widths[j]
   if(end>edge && j>i)break
   if(items[j].face)covers++
   if(items[j].decor.isNotBlank())decor++
   if(items[j].face||items[j].decor.isNotBlank()){
    if(run==1)singles++
    run=0
   }else run++
   val gap=(edge-end)/edge.coerceAtLeast(1f)
   // Prefer grouped spines and one focal object per row, especially at the edges.
   val score=cost[j+1]+1f+gap*gap*15f+
    .46f*(singles+if(run==1)1 else 0)+
    (if(decor>1)1.4f else 0f)+(if(covers>1).8f else 0f)+
    (if(decor+covers==0).28f else 0f)+(if(j-i<2)4f else 0f)
   if(score<cost[i]){cost[i]=score;next[i]=j+1}
   end+=if(items[j].ids.isEmpty())5f else .8f
  }
 }
 val result=items.toMutableList()
 var i=next[0]
 while(i in 1 until items.size){
  result[i]=items[i].copy(rowStart=true)
  i=next[i]
 }
 return result
}
