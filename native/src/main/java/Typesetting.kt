package app.q04ti.shelf.compose

internal data class ArchiveProse(val body:String,val start:Int)
private val heading=Regex("""(?i)^(?:(?:chapter|book|letter|part|volume)\s+(?:[ivxlcdm]+|[0-9]+|one|first)|introduction|preface|prologue|foreword)\s*[.:—-]?$""")
private val header=Regex("""(?i)^(?:introduction|preface)\.\s+[ivxlcdmu]{1,6}\.?$""")
private val scanner=Regex("""(?i)^digiti[sz]ed by (?:google|the internet archive)\.?$""")
private val runningHead=Regex("""(?i)^[ivxlcdm]{1,6}\s+(?:introduction|preface)\.?$""")
private val beforePunctuation=Regex(""" +([,;:!?])""")
private val spaces=Regex("""[\t \u00a0]+""")

// Reflow before assigning any text offsets. Keep the source notice on earlier pages.
internal fun archiveProse(raw:String):ArchiveProse{
 val input=raw.replace("\r\n","\n").replace('\r','\n')
 val contents=printedRows(input)
 val range=if(contents.isEmpty())IntRange.EMPTY else input.lastIndexOf("contents",contents.first().from,true)..contents.last().until
 var cursor=0
 val notice=raw.take(900).contains("digital copy of a book",true)
 val out=StringBuilder(raw.length)
 var start=0
 var empty=true
 var afterHeading=false
 var previous=""
 val sample=raw.lineSequence().map{it.trim()}.filter{it.isNotEmpty()}.take(240).toList()
 val verse=sample.size>12&&sample.count{it.length<38}>sample.size*.72
 for(line in input.lineSequence()){
 val lineStart=cursor
 cursor+=line.length+1
 if(range!=IntRange.EMPTY&&cursor-1>=range.first&&lineStart<=range.last){
 if(out.isNotEmpty())out.append('\n')
 out.append(line)
 previous=line;empty=true;afterHeading=true
 continue
 }
 val s=line.trim().replace(spaces," ")
 if(s.isEmpty()){empty=true;continue}
 if(scanner.matches(s)||header.matches(s)||runningHead.matches(s))continue
 if(s.length<=12&&s.none{it.isLetterOrDigit()}&&s.any{it in "■♦•"})continue
 val section=heading.matches(s)
 val split=previous.endsWith('-')&&s.first().isLowerCase()&&!verse
 val continued=s.first().isLowerCase()&&previous.lastOrNull() !in listOf('.','!','?',':','”','"')
 when{
 out.isEmpty()->Unit
 section->{
 out.append("\n\n")
 if(start==0&&notice&&out.length<15000)start=out.length
 }
 afterHeading->out.append("\n\n")
 split->out.setLength(out.length-1)
 verse->out.append(if(empty)"\n\n" else "\n")
 empty&&!continued->out.append("\n\u2003")
 else->out.append(' ')
 }
 out.append(s.replace(beforePunctuation,"$1"))
 previous=s;afterHeading=section;empty=false
 }
 return ArchiveProse(out.toString(),start)
}

// Retain the character indices used by highlights, folds, page history and notes.
internal fun bookParagraphs(text:String):String{
 if(!text.contains("\n\n")&&!text.contains("\n \n")&&!text.contains("\n\r\n"))return text
 val chars=text.toCharArray()
 var start=0
 for(i in chars.indices)if(chars[i]=='\n'){
 if(i-start>=48 && i<chars.lastIndex && chars[i-1].isLowerCase() &&
 (chars[i+1].isLowerCase() || chars[i+1].isDigit()) && text.regionMatches(start,"Project Gutenberg",0,17,true).not()) chars[i]=' '
 start=i+1
 }
 // Rewrite separators in place without allocating a regex match per paragraph.
 var cursor=0
 while(cursor<chars.size){
 val i=cursor++
 if(chars[i]!='\n')continue
 var j=cursor
 var last=i
 var count=1
 while(j<chars.size){
 when(chars[j]){
 '\n'->{last=j;count++}
 ' ','\t','\r'->Unit
 else->break
 }
 j++
 }
 if(last==i)continue
 val prose=i>0 && (text[i-1] in ".!?…”’\"'" || i-text.lastIndexOf('\n',i-1)>65)
 chars.fill('\u2060',i,last)
 if(count>2||prose)chars[last-1]='\n'
 if(count==2&&prose)chars[last]='\u2003'
 cursor=last+1
 }
 return String(chars)
}

internal fun editionStart(text:String,offset:Int,id:Int):Int{
 if(offset !in text.indices)return offset
 // Validate the heading before using the bundled edition's UTF-16 offset.
 val opening=when(id){
 84 -> 747 to "Letter 1"
 1661 -> 1223 to "I."
 345 -> 1269 to "CHAPTER 1"
 2701 -> 1165 to "ETYMOLOGY."
 98 -> 12388 to "I"
 74 -> 2670 to "CHAPTER I"
 76 -> 2453 to "CHAPTER I."
 1260 -> 6540 to "CHAPTER I"
 1400 -> 827 to "Chapter I"
 46 -> 683 to "PREFACE"
 730 -> 6101 to "CHAPTER I"
 766 -> 3083 to "PREFACE TO 1850 EDITIO"
 36 -> 15540 to "BOOK ONE"
 5230 -> 2406 to "CHAPTER I"
 120 -> 14630 to "PART ONE"
 55 -> 12065 to "Introduction"
 105 -> 11002 to "Chapter 1"
 135 -> 29217 to "CHAPTER I"
 1399 -> 654 to "Part One"
 2554 -> 5174 to "PART I"
 2852 -> 637 to "Chapter 1. Mr. Sherloc"
 244 -> 1668 to "PART I."
 113 -> 1774 to "CHAPTER I"
 829 -> 12200 to "CHAPTER I."
 2265 -> 16015 to "Actus Primus. Scoena P"
 215 -> 910 to "Chapter I. Into the Pr"
 521 -> 10734 to "CHAPTER I - START IN L"
 60 -> 11352 to "CHAPTER I             "
 else -> null
 }
 if(opening!=null && opening.first>offset && opening.first<text.length &&
 text.substring(opening.first,minOf(text.length,opening.first+120)).trimStart().startsWith(opening.second))return opening.first
 val first=text.substring(offset,minOf(text.length,offset+1600))
 if(!Regex("""^(?:This eBook was )?Produced by\b""",RegexOption.IGNORE_CASE).containsMatchIn(first))return offset
 if(id==84){
 val letter=first.indexOf("\nLetter 1")
 if(letter>=0)return offset+letter+1
 }
 val end=first.indexOf("\n\n")
 return if(end>=0&&end+2<first.length)offset+end+2 else offset
}
