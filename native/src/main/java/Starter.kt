package app.q04ti.shelf.compose

import org.json.JSONArray
import org.json.JSONObject

// Keep the reading queue independent from the display order.
internal fun starterLibrary(data:JSONObject):JSONObject{
 val order=listOf(11,16,113,236,55,45,120,74,76,521,215,829,2701,
 1342,158,105,161,141,121,514,1260,768,174,84,345,43,209,
 1661,2852,244,35,36,5230,159,46,1400,730,766,98,1184,1257,135,
 1399,2600,2554,28054,996,2265,205,60)
 val colors=listOf("#284E46","#6F3434","#233D59","#865132","#384D41","#542E42","#3A4953","#976A33")
 val patterns=listOf(0,7,0,1,3,0,2,8,0,6,4,0)
 val books=data.getJSONArray("books").objects().map{b->
 val i=order.indexOf(b.optInt("archiveId"))
 if(i<0)b else {
 val style=patterns[i%patterns.size]
 val material=when(style){0->"Leather";1,6->"Paper";3,8->"Linen";else->"Cloth"}
 b.with("jacketStyle" to style,"color" to colors[i%colors.size],"spineMaterial" to material)
 }
 }
 val display=books.sortedBy{order.indexOf(it.optInt("archiveId")).let{i->if(i<0)Int.MAX_VALUE else i}}
 val items=JSONArray()
 val accents=mapOf(3 to ("pothos" to 89),11 to ("globe" to 90),19 to ("clock" to 83),
 27 to ("bust" to 97),36 to ("camera" to 73),44 to ("cat" to 83))
 display.forEachIndexed{i,b->
 accents[i]?.let{(kind,size)->items.put(Slot("studio-$kind",decor="studio:$kind",size=size).json())}
 items.put(Slot(b.id(),listOf(b.id()),face=b.optInt("archiveId") in setOf(11,1342,1661,1400,2600)).json())
 }
 return data.with("books" to JSONArray(books),
 "layouts" to JSONObject().put("All books",JSONObject().put("items",items)),
 "homeDecor" to JSONArray(listOf("studio:fern","")),
 "shelfFinishes" to JSONObject().put("",ShelfFinish("oak",100,50,preset=1).json()))
}
