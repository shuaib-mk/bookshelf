package app.q04ti.shelf.compose

import java.text.Normalizer
import org.json.JSONObject

private val marks=Regex("""[\p{M}ـ]""")
private val separators=Regex("""[^\p{L}\p{N}]+""")
internal fun searchKey(s:String)=Normalizer.normalize(s,Normalizer.Form.NFKD).lowercase()
 .replace(marks,"").replace('ى','ي').replace('ک','ك').replace('ی','ي')
 .map{if(it.isDigit())it.digitToInt().digitToChar() else it}.joinToString("")
 .replace(separators," ").trim()

internal class BookIndex(private val books:List<JSONObject>){
 private class Entry(val book:JSONObject){
  val title=searchKey(book.str("title"))
  val author=searchKey(book.str("author"))
  val isbn=searchKey(book.str("isbn")).replace(" ","")
  val words=(title+" "+author+" "+searchKey(listOf("series","category","tags","publisher","year").joinToString(" "){book.str(it)})).split(" ")
 }
 private val items by lazy { books.map(::Entry) }
 fun find(query:String):List<JSONObject>{
  val q=searchKey(query)
  if(q.isBlank())return if(query.isBlank())books else emptyList()
  val terms=q.split(" ").distinct()
  val compact=q.replace(" ","")
  return items.mapNotNull{e->
   val score=when{
    e.title==q||e.isbn==compact->0
    e.title.startsWith(q)->1
    e.author.startsWith(q)||e.isbn.startsWith(compact)->2
    e.title.contains(q)||e.author.contains(q)->3
    terms.all{term->e.words.any{it.startsWith(term)}}->4
    terms.all{term->e.words.any{term in it}}->5
    else->return@mapNotNull null
   }
   e.book to score
  }.sortedBy{it.second}.map{it.first}
 }
}

// Sample across the book so an English scanning notice cannot set the binding.
internal fun readingFlow(text:String,language:String=""):Int{
 var rtl=0;var ltr=0
 for(k in 0..7){
  val begin=(text.length-1024).coerceAtLeast(0)*k/8
  for(i in begin until minOf(begin+1024,text.length)){
   when(Character.getDirectionality(text[i])){
    Character.DIRECTIONALITY_RIGHT_TO_LEFT,Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC->rtl++
    Character.DIRECTIONALITY_LEFT_TO_RIGHT->ltr++
   }
  }
  if(text.length<=1024)break
 }
 val hint=language.lowercase().replace('_','-').substringBefore('-').substringBefore(',').trim()
 return if(rtl>ltr||language.split('-','_').any{it.lowercase() in setOf("arab","hebr","thaa","syrc")}||hint in setOf("ar","ara","arabic","العربية","fa","fas","ur","urd","he","heb","iw","per","fas-ir","persian","فارسی","urdu","اردو","hebrew","עברית","ps","pus","sd","snd","ug","uig","yi","yid","ckb","dv","div"))-1 else 1
}
