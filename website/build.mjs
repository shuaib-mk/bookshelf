import {createHash} from 'node:crypto'
import {existsSync, mkdirSync, readFileSync, writeFileSync, copyFileSync} from 'node:fs'
import {fileURLToPath} from 'node:url'
process.chdir(fileURLToPath(new URL('.', import.meta.url)))
const config=JSON.parse(readFileSync('versions.json','utf8'))
const {standard,lite,notes}=config
const dist='public/releases'
mkdirSync(dist,{recursive:true})
async function publish(version,light){
 if(!/^\d+\.\d+\.\d+$/.test(version))throw Error('Invalid version')
 const filename='Readvyn-'+(light?'Lite-':'')+version+'.apk'
 const source='packages/'+filename
 const path=light&&version==='1.0.0'?'shelf-lite-v'+version+'/q04ti-Shelf-Lite-release.apk':'readvyn-v'+version+'/'+filename
 let file
 if(existsSync(source))file=readFileSync(source)
 else{
  const request=await fetch('https://github.com/shuaib-mk/bookshelf/releases/download/'+path)
  if(!request.ok)throw Error('Add '+source+' before deploying. Release HTTP '+request.status)
  file=Buffer.from(await request.arrayBuffer())
 }
 const sha256=createHash('sha256').update(file).digest('hex')
 const expected=light?config.liteHash:config.standardHash
 if(!file.length||file.length>300000000||file.readUInt32LE(0)!==0x04034b50||sha256!==expected)throw Error('Unexpected APK: '+filename)
 writeFileSync(dist+'/'+filename,file)
 const data={package:'app.q04ti.shelf.compose'+(light?'.lite':''),version,bytes:file.length,sha256}
 writeFileSync(dist+(light?'/lite.json':'/standard.json'),JSON.stringify(data))
 return {size:(file.length/1e6).toFixed(1),line:sha256+'  '+filename+'\n'}
}
// Independent website packages can still use the pinned GitHub mirror.
if(existsSync('../native/starter-assets/starter.json')){
 const catalog=JSON.parse(readFileSync('../native/starter-assets/starter.json','utf8'))
 mkdirSync('public/classics',{recursive:true})
 for(const [id,[length,hash]] of Object.entries(catalog)){
  if(!/^\d+$/.test(id))throw Error('Invalid classic id')
  const body=readFileSync('../native/src/main/assets/books/'+id+'.txt')
  if(body.length!==length||createHash('sha256').update(body).digest('hex')!==hash)throw Error('Classic changed '+id)
  writeFileSync('public/classics/'+id+'.txt',body)
 }
}
const main=await publish(standard,false)
const small=await publish(lite,true)
writeFileSync(dist+'/SHA256SUMS.txt',main.line+small.line)
const safe=notes.replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;')
const page=readFileSync('index.html','utf8').replaceAll('@standard',standard).replaceAll('@liteSize',small.size).replaceAll('@lite',lite).replaceAll('@size',main.size).replaceAll('@notes',()=>safe)
writeFileSync('public/index.html',page)
for(const file of ['icon.svg','style.css','library.webp','binding.webp','reading.webp','privacy.txt'])copyFileSync(file,'public/'+file)

const extras=JSON.parse(readFileSync('extras/catalog.json','utf8'))
if(!Array.isArray(extras)||readFileSync('extras/catalog.json').length>2000000)throw Error('Invalid or oversized shelf catalog')
const ids=new Set()
mkdirSync('public/extras',{recursive:true})
for(const item of extras){
 if(typeof item.id!=='string'||item.id.endsWith('-preview')||typeof item.name!=='string'||!item.name.trim()||item.name.length>42||!/^[a-z0-9-]{1,48}$/.test(item.id)||ids.has(item.id)||!['decor','finish'].includes(item.type))throw Error('Invalid extra '+item.id)
 ids.add(item.id)
 for(const suffix of ['.webp','-preview.webp']){
  const path='extras/'+item.id+suffix
  const data=readFileSync(path)
  if(!data.length||data.length>(suffix==='.webp'?2000000:65536)||data.toString('ascii',8,12)!=='WEBP')throw Error('Invalid WebP '+path)
  if(suffix==='.webp'&&createHash('sha256').update(data).digest('hex')!==item.sha256)throw Error('Hash mismatch '+path)
  writeFileSync('public/'+path,data)
  if(!readFileSync('public/'+path).equals(data))throw Error('Failed to publish '+path)
 }
}
copyFileSync('extras/catalog.json','public/extras/catalog.json')
console.log('Published '+ids.size+' extras with previews in public/extras')
