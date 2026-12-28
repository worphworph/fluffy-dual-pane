import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
const source = fs.readFileSync(new URL('../../main/assets/integrated-reader/reader-startup.js', import.meta.url), 'utf8')
const { openFoliateBook, firstLinearSection } = await import('data:text/javascript;base64,'+Buffer.from(source).toString('base64'))

const neutral = { name: 'neutral.epub', size: 1024, type: 'application/epub+zip' }
function fakeView({ saved = null, failSaved = false, missing = false, hang = false } = {}) {
    const calls = []
    let loaded = false
    const view = {
        book: { sections: [{linear:'no'}, {linear:'yes'}, {linear:'yes'}] },
        renderer: { getContents: () => loaded && !missing ? [{ doc: { body: {}, documentElement: {localName:'html'}, URL:'blob:https://fluffy-reader.invalid/test' } }] : [] },
        open: async file => { calls.push(['open',file.name]); if(hang) await new Promise(()=>{}) },
        resolveNavigation: cfi => cfi===saved ? {index:2} : null,
        init: async opts => { calls.push(['init',opts.lastLocation]); if(failSaved)throw new Error('invalid anchor');loaded=true },
        goTo: async index => { calls.push(['go',index]);loaded=true;return {index} }
    }
    return {view,calls}
}
test('fresh neutral EPUB explicitly opens first linear section, including a zero index',async()=>{
    const {view,calls}=fakeView()
    assert.equal(firstLinearSection([{linear:'yes'}]),0)
    const phase=[]
    await openFoliateBook(view,neutral,'',()=>calls.push(['prepare']),p=>phase.push(p),100)
    assert.deepEqual(calls,[['open','neutral.epub'],['prepare'],['go',1]])
    assert.deepEqual(phase,['reading','first_page'])
})
test('reopen preserves a valid saved EPUB CFI',async()=>{
    const cfi='epubcfi(/6/4!/4/2/1:0)'
    const {view,calls}=fakeView({saved:cfi})
    await openFoliateBook(view,neutral,cfi,()=>{},()=>{},100)
    assert.deepEqual(calls,[['open','neutral.epub'],['init',cfi]])
})
test('invalid saved CFI falls back only to first readable section',async()=>{
    const {view,calls}=fakeView()
    await openFoliateBook(view,neutral,'invalid',()=>{},()=>{},100)
    assert.deepEqual(calls,[['open','neutral.epub'],['go',1]])
})
test('a rejected saved-anchor load can recover without forgetting the preference early',async()=>{
    const cfi='epubcfi(/6/4!/4/2/1:0)'
    const {view,calls}=fakeView({saved:cfi,failSaved:true})
    await openFoliateBook(view,neutral,cfi,()=>{},()=>{},100)
    assert.deepEqual(calls,[['open','neutral.epub'],['init',cfi],['go',1]])
})
test('hung book load and page navigation fail instead of spinning forever',async()=>{
    const book=fakeView({hang:true})
    await assert.rejects(openFoliateBook(book.view,neutral,'',()=>{},()=>{},15),e=>e.code==='read_timeout')
    assert.equal(book.calls.length,1)
    const page=fakeView()
    page.view.goTo=async()=>new Promise(()=>{})
    await assert.rejects(openFoliateBook(page.view,neutral,'',()=>{},()=>{},15),e=>e.code==='page_timeout')
})
test('navigation resolving without actual content is not ready',async()=>{
    const {view}=fakeView({missing:true})
    await assert.rejects(openFoliateBook(view,neutral,'',()=>{},()=>{},100),e=>e.code==='page_unavailable')
})

function crc32(bytes) {
    let crc=0xffffffff
    for(const x of bytes) {
        crc ^= x
        for(let i=0;i<8;i++) crc=(crc>>>1)^((crc&1)?0xedb88320:0)
    }
    return (crc^0xffffffff)>>>0
}
function minimalEpub() {
    const files=[
        ['mimetype','application/epub+zip'],
        ['META-INF/container.xml','<container xmlns="urn:oasis:names:tc:opendocument:xmlns:container" version="1.0"><rootfiles><rootfile full-path="OEBPS/book.opf" media-type="application/oebps-package+xml"/></rootfiles></container>'],
        ['OEBPS/book.opf','<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">neutral</dc:identifier><dc:title>Neutral fixture</dc:title><dc:language>en</dc:language></metadata><manifest><item id="a" href="chapter.xhtml" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="a"/></spine></package>'],
        ['OEBPS/chapter.xhtml','<html xmlns="http://www.w3.org/1999/xhtml"><head><title>Neutral</title></head><body><p>Neutral sample.</p></body></html>']
    ]
    let offset=0; const local=[], central=[]
    for(const [name,text] of files){
        const n=Buffer.from(name), data=Buffer.from(text), crc=crc32(data)
        const l=Buffer.alloc(30);l.writeUInt32LE(0x04034b50,0);l.writeUInt16LE(20,4);l.writeUInt32LE(crc,14);l.writeUInt32LE(data.length,18);l.writeUInt32LE(data.length,22);l.writeUInt16LE(n.length,26)
        local.push(l,n,data)
        const c=Buffer.alloc(46);c.writeUInt32LE(0x02014b50,0);c.writeUInt16LE(20,4);c.writeUInt16LE(20,6);c.writeUInt32LE(crc,16);c.writeUInt32LE(data.length,20);c.writeUInt32LE(data.length,24);c.writeUInt16LE(n.length,28);c.writeUInt32LE(offset,42)
        central.push(c,n);offset+=l.length+n.length+data.length
    }
    const cd=Buffer.concat(central),e=Buffer.alloc(22);e.writeUInt32LE(0x06054b50,0);e.writeUInt16LE(files.length,8);e.writeUInt16LE(files.length,10);e.writeUInt32LE(cd.length,12);e.writeUInt32LE(offset,16)
    return Buffer.concat([...local,cd,e])
}
test('real neutral EPUB ZIP is readable through the packaged range-compatible BlobReader',async()=>{
    const zipSource=fs.readFileSync(new URL('../../main/assets/integrated-reader/foliate/vendor/zip.js',import.meta.url),'utf8')
    const {configure,ZipReader,BlobReader,TextWriter}=await import('data:text/javascript;base64,'+Buffer.from(zipSource).toString('base64'))
    configure({useWebWorkers:false})
    const bytes=minimalEpub()
    const adapter={size:bytes.length,slice(start,end){const b=bytes.subarray(start,end);return{size:b.length,arrayBuffer:async()=>b.buffer.slice(b.byteOffset,b.byteOffset+b.byteLength)}},arrayBuffer:async()=>bytes.buffer.slice(bytes.byteOffset,bytes.byteOffset+bytes.byteLength)}
    const zr=new ZipReader(new BlobReader(adapter))
    const entries=await zr.getEntries()
    assert.equal(await entries.find(e=>e.filename==='mimetype').getData(new TextWriter()),'application/epub+zip')
    assert.match(await entries.find(e=>e.filename==='OEBPS/chapter.xhtml').getData(new TextWriter()),/Neutral sample/)
    await zr.close()
})
