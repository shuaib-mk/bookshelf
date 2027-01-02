package app.q04ti.shelf.compose
import android.graphics.*
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BindingRenderTest {
 @Test fun jacketReleaseStaysParallelAcrossTheFullHeight(){
  val slot=SlotClearance().apply{left=0f;right=0f}
  val frame=Bitmap.createBitmap(600,600,Bitmap.Config.ARGB_8888)
  val canvas=Canvas(frame)
  val outline=Path()
  for(deg in listOf(-40,0,40))for(side in listOf(-1,1))for(width in listOf(16f,50f,98f)){
   val angle=Math.toRadians(deg.toDouble())
   val s=kotlin.math.sin(angle).toFloat()
   val c=kotlin.math.cos(angle).toFloat()
   val offset=(width*.5f+24f)*side
   outline.bindingOutline(c*offset,s*offset,24f,210f,s,c,
    androidx.compose.ui.geometry.Offset.Zero,1f)
   for(step in listOf(0,1,2,3,4,3,2,1,0)){
    frame.eraseColor(Color.WHITE)
    canvas.save()
    canvas.translate(300f,300f)
    slot.adjacent=outline
    val reach=slot.boardReach(40f*side,step*.25f)
    check(kotlin.math.abs(reach-(40-10*step)*side)<.001f)
    if(step<4)canvas.clipOutPath(outline)
    canvas.rotate(deg.toFloat())
    canvas.drawRect(-width*.5f+minOf(0f,reach),-210f,width*.5f+maxOf(0f,reach),0f,
     Paint().apply{color=Color.RED})
    canvas.restore()
    for(height in listOf(5,105,205))for(d in listOf(-4,5,15,25,35)){
     val x=(width*.5f+d)*side
     val actual=frame.getPixel((300+c*x+s*height).toInt(),(300+s*x-c*height).toInt())
     check(actual==if(d<0)Color.RED else Color.WHITE){"lean=$deg side=$side width=$width step=$step h=$height d=$d"}
    }
   }
  }
 }
 @Test fun measuredNeighbourDoesNotClipTheJacketTwice(){
  val art=BookArt(RuntimeEnvironment.getApplication())
  val book=org.json.JSONArray(File("src/main/assets/archive.json").readText()).objects().first()
  val vol=Volume(art,book)
  val origin=androidx.compose.ui.geometry.Rect(0f,0f,48f,220f)
  val reference=Bitmap.createBitmap(300,420,Bitmap.Config.ARGB_8888)
  val measured=Bitmap.createBitmap(300,420,Bitmap.Config.ARGB_8888)
  val room=SlotClearance().apply{
   adjacent=Path()
   left=0f;right=0f;leftHeight=215f;rightHeight=215f
  }
  // The caller has already applied the measured contour. The model
  // must preserve every remaining pixel, even in a tight slot.
  for(dx in listOf(-22f,22f))for(t in listOf(0f,.035f,.09f)){
   for(frame in listOf(reference,measured)){
    frame.eraseColor(Color.TRANSPARENT)
    vol.clearance=if(frame===reference)null else room
    room.left=24f;room.right=24f
    vol.drawPickup(Canvas(frame),300f,420f,90f-48f*t,-16f*t,1f,t,t,
     androidx.compose.ui.geometry.Offset(dx,-13f),origin,true,.6f)
   }
   check(reference.sameAs(measured)){"Duplicate jacket cut at $dx, $t"}
  }
 }
 @Test fun movingCoverCannotBleedThroughNeighbourPages(){
  val frame=Bitmap.createBitmap(420,420,Bitmap.Config.ARGB_8888)
  val c=Canvas(frame)
  val outline=Path()
  for(a in listOf(-32,-15,0,15,32))for(half in listOf(9f,24f,47f))
   for(height in listOf(130f,265f))for(side in listOf(-1,1)){
    val angle=Math.toRadians(a.toDouble())
    val s=kotlin.math.sin(angle).toFloat()
    val co=kotlin.math.cos(angle).toFloat()
    val edge=androidx.compose.ui.geometry.Offset(18f*side,-12f)
    outline.bindingOutline(210f,340f,half,height,s,co,edge,1f)
    frame.eraseColor(Color.WHITE)
    c.save()
    c.clipOutPath(outline)
    c.drawColor(Color.RED)
    c.restore()
    fun pixel(x:Float,y:Float)=frame.getPixel((210+co*x-s*y).toInt(),(340+s*x+co*y).toInt())
    check(pixel(0f,-height*.5f)==Color.WHITE)
    check(pixel(edge.x*.5f,-height-6f)==Color.WHITE)
    check(pixel(edge.x,-height-16f)==Color.RED){"$a $side $half $height: ${pixel(edge.x,-height-16f)}"}
    check(pixel((half+5)*side,-height*.5f)==Color.RED)
   }
 }
 @Test fun transparentDecorCornersLeaveTheJacketVisible(){
  val bitmap=Bitmap.createBitmap(100,100,Bitmap.Config.ARGB_8888)
  Canvas(bitmap).drawCircle(30f,50f,25f,Paint().apply{color=Color.RED})
  for(flip in listOf(false,true)){
   val outline=DecorOutline(bitmap,0f,-100f,100f,100f,flip)
   val path=outline.silhouette(androidx.compose.ui.geometry.Rect(0f,0f,20f,100f))
   val region=Region()
   region.setPath(path,Region(0,0,120,100))
   check(!region.contains(11,3))
   check(region.contains(if(flip)80 else 40,50))
   check(!region.contains(if(flip)40 else 80,50))
  }
 }
 @Test fun customArtChangesOnTheSameBookWithoutResizingIt(){
  val art=BookArt(RuntimeEnvironment.getApplication())
  val book=org.json.JSONObject().with("id" to "custom","title" to "Custom","total" to 300)
  val height=book.shelfHeight()
  for(color in listOf(Color.RED,Color.BLUE)){
   val data=photoData(Bitmap.createBitmap(160,240,Bitmap.Config.ARGB_8888).apply{eraseColor(color)})
   val edited=book.with("image" to data,"spine" to data,"back" to data)
   check(edited.shelfHeight()==height)
   for(image in listOf(art.thumbnail(edited),art.face(edited,"image"),art.face(edited,"spine"),art.face(edited,"back"))){
    val pixel=image.getPixel(image.width/2,image.height/2)
    check(kotlin.math.abs(Color.red(pixel)-Color.red(color))<15 && kotlin.math.abs(Color.blue(pixel)-Color.blue(color))<15)
   }
  }
 }
 @Test fun shelfShadowsFadeToWood(){
  for(wide in listOf(true,false)){
   val mask=penumbraMask(wide)
   for(i in 0..63){
    check(Color.alpha(mask.getPixel(i,0))==0 && Color.alpha(mask.getPixel(0,i))==0)
    check(Color.alpha(mask.getPixel(i,63))==0 && Color.alpha(mask.getPixel(63,i))==0)
   }
   for(i in 1..31)check(Color.alpha(mask.getPixel(i,32))-Color.alpha(mask.getPixel(i-1,32)) in 0..25)
  }
  check(shelfContactAlpha(0f)==1f && shelfContactAlpha(clearShelf)==0f && shelfContactAlpha(1f)==0f)
 }
 @Test fun narrowJacketAveragesFinePrintAndTracksEdits(){
  val art=BookArt(RuntimeEnvironment.getApplication())
  val stripes=Bitmap.createBitmap(480,720,Bitmap.Config.ARGB_8888)
  for(x in 0 until 480)for(y in 0 until 720)
   stripes.setPixel(x,y,if(x%2==0)Color.BLACK else Color.WHITE)
  val filtered=art.grazingCover(stripes)
  check(Color.red(filtered.getPixel(5,5)) in 120..135)
  check(art.grazingCover(stripes)===filtered)
  stripes.eraseColor(Color.RED)
  check(art.grazingCover(stripes).getPixel(5,5)==Color.RED)
 }
 @Test fun closedBindingsStaySolidThroughRotation(){
  val art=BookArt(RuntimeEnvironment.getApplication())
  val image=Bitmap.createBitmap(240,260,Bitmap.Config.ARGB_8888)
  val canvas=Canvas(image)
  val pixels=IntArray(240*260)
  for((i,material) in listOf("Hardcover","Leather","Paperback").withIndex()){
   val book=org.json.JSONObject().with("id" to "solid$i","binding" to material,"title" to "New book",
    "total" to listOf(42,1400,260)[i],"language" to if(i==1)"ar" else "en")
   val model=Volume(art,book)
   model.preparePickup()
   for(yaw in -180..175 step 15)for(pitch in listOf(-46,-12,0,16,48)){
    image.eraseColor(Color.TRANSPARENT)
    model.draw(canvas,240f,260f,yaw.toFloat(),pitch.toFloat(),1f,1f)
    image.getPixels(pixels,0,240,0,0,240,260)
    for(y in 82..178 step 4){
     val start=y*240
     val first=(0..239).first{Color.alpha(pixels[start+it])>200}
     val last=(239 downTo 0).first{Color.alpha(pixels[start+it])>200}
     for(x in first+2..last-2){
      // Only the antialiased cover lip may be partially covered.
      val minimum=if(x==first+2 || x==last-2)180 else 220
      check(Color.alpha(pixels[start+x])>=minimum){"Hole in $material at yaw $yaw pitch $pitch ($x,$y)"}
     }
    }
   }
  }
 }
 @Test fun paperCacheKeepsMarksAndMaterialsCurrent(){
  val art=BookArt(RuntimeEnvironment.getApplication())
  val b=org.json.JSONObject().with("id" to "check","title" to "Test","total" to 240,"page" to 0,"binding" to "Hardcover")
  val first=Volume(art,b)
  val again=Volume(art,b)
  check(first.page===again.page && first.fore===again.fore)
  check(first.matrix!==again.matrix)
  val read=Volume(art,b.with("page" to 100))
  check(!first.fore.sameAs(read.fore))
  val aged=Volume(art,b.with("edgeTone" to "Honey"))
  check(!first.page.sameAs(aged.page))
 }
 @Test fun bindingContinuityAndWear(){
  val art=BookArt(RuntimeEnvironment.getApplication())
  val b=org.json.JSONObject().with("id" to "foil","title" to "The River","author" to "Ada","total" to 500,"binding" to "Leather","color" to "#372218")
  val shelf=b.bindingBody()
  val volume=Volume(art,b)
  check(volume.body===shelf && volume.spine===art.face(b,"spine"))
  check(volume.depth==shelf.depth && volume.spine.width==shelf.width)
  val used=b.with("turns" to 600,"page" to 350)
  check(used.bindingBody().wear==0f)
  val aged=used.with("aging" to true)
  check(aged.bindingBody().wear>0f)
  check(!art.face(aged,"spine").sameAs(volume.spine))
  check(art.face(aged.with("aging" to false),"spine").sameAs(volume.spine))
  val gold=Bitmap.createBitmap(64,64,Bitmap.Config.ARGB_8888)
  Canvas(gold).drawRect(8f,8f,20f,32f,android.graphics.Paint().apply{color=0xffdbac46.toInt()})
  Foil.impress(gold,0f)
  val mask=checkNotNull(Foil.mask(gold))
  check(Color.alpha(mask.getPixel(14,18))>0 && mask.getPixel(0,0)==0)
 }
 @Test fun closedBookAngles(){
  val art=BookArt(RuntimeEnvironment.getApplication())
  val catalog=org.json.JSONArray(File("src/main/assets/archive.json").readText()).objects()
  val output=Bitmap.createBitmap(1200,900,Bitmap.Config.ARGB_8888)
  val canvas=Canvas(output)
  canvas.drawColor(Color.rgb(38,35,32))
  for((i,binding) in listOf("Hardcover","Leather","Paperback").withIndex()){
   val book=catalog[i].with("id" to "render$i","binding" to binding,"language" to if(i==1)"ar" else "en")
   val model=Volume(art,book)
   for(surface in listOf(model.page,model.fore)){
    for(y in 0 until surface.height step 3)for(x in 0 until surface.width step 3)
     check(Color.alpha(surface.getPixel(x,y))==255)
   }
   for((j,angle) in listOf(38f,-52f,115f,180f).withIndex()){
    canvas.save()
    canvas.translate(j*300f,i*300f)
    model.draw(canvas,300f,300f,angle,if(j%2==0)-28f else 28f,1f,1f)
    canvas.restore()
    check(output.getPixel(j*300+150,i*300+150)!=Color.rgb(38,35,32))
   }
  }
  File("build/binding-check.png").outputStream().use{output.compress(Bitmap.CompressFormat.PNG,100,it)}
 }

 @Test fun shelfPickupFrames(){
  val art=BookArt(RuntimeEnvironment.getApplication())
  val catalog=org.json.JSONArray(File("src/main/assets/archive.json").readText()).objects()
  val output=Bitmap.createBitmap(1200,2720,Bitmap.Config.ARGB_8888)
  val frame=Bitmap.createBitmap(240,340,Bitmap.Config.ARGB_8888)
  val sheet=Canvas(output)
  sheet.drawColor(Color.rgb(44,40,37))
  val c=Canvas(frame)
  for(row in 0..7){
   val side=row!=2
   val book=if(row==4)catalog.first{it.optInt("archiveId")==209} else catalog.first{it.optInt("archiveId")==158}.with("id" to "test$row","binding" to "Hardcover","language" to if(row==1)"ar" else "en")
   val vol=Volume(art,book)
   vol.preparePickup()
   val edge=androidx.compose.ui.geometry.Offset(if(row==0)19f else if(side)-25f else 5f,if(side)-19f else -7f)
   val origin=androidx.compose.ui.geometry.Rect(0f,0f,if(row==4)23f else if(side)50f else 139f,215f)
   if(row>=5)vol.clearance=SlotClearance().apply{
    left=0f;right=0f;leftHeight=if(row==5||row==7)195f else 230f;rightHeight=230f
    if(row==7)leftSweep=105f
   }
   val lean=if(row==7)28f else if(row==4)-2f else if(row==1||row==3)24f else 0f
   val start=if(side)90f else 0f
   val samples=listOf(.055f,.135f,clearShelf,.48f,1f)
   val path=PickupPath()
   val resistance=book.weightProfile().resistance
   val pixels=IntArray(240*340)
   val timed=(0..35).map{shelfTimeline(it/35f)}
   for(raw in (samples+timed+(0..40).map{it/40f}).distinct()){
    val j=samples.indexOf(raw)
    val t=freeTravel(raw)
    frame.eraseColor(Color.TRANSPARENT)
    path.update(raw,t,edge,lean,origin.height,340f,resistance,vol.clearance)
    val travel=t
    c.save()
    c.translate(0f,-path.lift)
    c.rotate(lean*(1-t),120f,170f+origin.height*.5f)
    c.extractFromRow(edge,raw,t,vol.clearance)
    val base=minOf(240f/680f,340f/930f)
    val sx=origin.width/(base*(if(side)vol.depth else 480f))
    val sy=origin.height/(base*720f)
    c.scale((sx+(1-sx)*travel)*path.scale,(sy+(1-sy)*travel)*path.scale,120f,170f)
    vol.drawPickup(c,240f,340f,start+(42f-start)*path.wrist,-16f*t,1f,t,travel,edge,origin,side,exposedLength(raw))
    c.restore()
    val pull=pullDistance(raw,t)
    val lateral=-vol.clearance.outward(edge.x)
    val angle=Math.toRadians((lean*(1-t)).toDouble())
    val cx=(120+origin.height*.5*kotlin.math.sin(angle)-pull*(lateral*kotlin.math.cos(angle)-edge.y*kotlin.math.sin(angle))).toInt()
    val cy=(170-path.lift+origin.height*.5*(1-kotlin.math.cos(angle))-pull*(lateral*kotlin.math.sin(angle)+edge.y*kotlin.math.cos(angle))).toInt()
    check(Color.alpha(frame.getPixel(cx,cy))>240){"Gap at $cx,$cy for $raw, row $row"}
    // This edition has a red jacket. Check for a continuous light paper edge
    // above its title even when rotating through a nearly edge-on pose.
    frame.getPixels(pixels,0,240,0,0,240,340)
    var paper=0
    for(i in 0 until 240*110){
     val pixel=pixels[i]
     if(Color.alpha(pixel)>220 && Color.green(pixel)>135 && Color.blue(pixel)>105 &&
        kotlin.math.abs(Color.red(pixel)-Color.green(pixel))<45)paper++
    }
    if(raw>=gripEnd)check(paper>30){"Missing page block at progress $raw, row $row ($paper pixels)"}
    if(raw<clearShelf && lean==0f){
     val dx=-lateral*exposedLength(raw)
     val half=origin.width*.5f*path.scale
     val left=(120f-half+dx+if(row>=5)0f else minOf(0f,edge.x)).toInt()-1
     val right=(120f+half+dx+maxOf(0f,edge.x)).toInt()+1
     for(x in 0 until 240)if(x !in left..right)check(Color.alpha(pixels[170*240+x])==0)
    }
    if(j>=0)sheet.drawBitmap(frame,j*240f,row*340f,null)
   }
  }
  File("build/pickup-check.png").outputStream().use{output.compress(Bitmap.CompressFormat.PNG,100,it)}
 }
}
