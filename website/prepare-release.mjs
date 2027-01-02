import {readFileSync,writeFileSync} from 'node:fs'
import {createHash} from 'node:crypto'

const release=JSON.parse(readFileSync(process.argv[2],'utf8'))
const version=release.tag_name.match(/^readvyn-v(\d+\.\d+\.\d+)$/)?.[1]
if(!version||release.draft||release.prerelease)throw Error('Expected a stable Readvyn release')
const config=new URL('versions.json',import.meta.url)
const current=JSON.parse(readFileSync(config,'utf8'))
function digest(edition){
 const name='Readvyn-'+edition+version+'.apk'
 const bytes=readFileSync(new URL('packages/'+name,import.meta.url))
 const hash=createHash('sha256').update(bytes).digest('hex')
 const asset=release.assets.find(a=>a.name===name)
 if(asset?.digest && asset.digest!=='sha256:'+hash)throw Error('Release digest mismatch for '+name)
 return hash
}
for(const previous of [current.standard,current.lite]){
 if(version.localeCompare(previous,'en',{numeric:true})<0)throw Error('Refusing downgrade from '+previous)
}
writeFileSync(config,JSON.stringify({standard:version,lite:version,standardHash:digest(''),liteHash:digest('Lite-'),notes:release.body?.trim()||'Readvyn '+version},null,2)+'\n')
