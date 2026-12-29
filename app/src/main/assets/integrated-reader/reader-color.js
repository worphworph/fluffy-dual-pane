// Equivalent to app.fluffy.ui.util.PdfDarkMode Android ColorMatrix.
// SVG offsets are normalized to 0..1; sRGB is explicit to match bitmap channels.
const WARM_R=1, WARM_G=.92, WARM_B=.72
const luminance=[.299,.587,.114]
export const pdfReaderMatrices = Object.freeze({
    sepia: [...[WARM_R,WARM_G,WARM_B].flatMap(w => [
        ...luminance.map(v => -v*w), 0, w
    ]),0,0,0,1,0],
    preserve: [
        .402,-1.174,-.228,0,1,
        -.598,-.174,-.228,0,1,
        -.598,-1.174,.772,0,1,
        0,0,0,1,0
    ]
})
const NS='http://www.w3.org/2000/svg'
let installed=false
function install(){
    if(installed)return
    const svg=document.createElementNS(NS,'svg')
    svg.setAttribute('width','0');svg.setAttribute('height','0')
    svg.setAttribute('aria-hidden','true')
    svg.style.position='absolute';svg.style.pointerEvents='none'
    const defs=document.createElementNS(NS,'defs')
    for(const [mode,values] of Object.entries(pdfReaderMatrices)){
        const filter=document.createElementNS(NS,'filter')
        filter.id='fluffy-reader-pdf-'+mode
        filter.setAttribute('color-interpolation-filters','sRGB')
        filter.setAttribute('x','0%');filter.setAttribute('y','0%')
        filter.setAttribute('width','100%');filter.setAttribute('height','100%')
        const matrix=document.createElementNS(NS,'feColorMatrix')
        matrix.setAttribute('type','matrix')
        matrix.setAttribute('values',values.join(' '))
        filter.append(matrix);defs.append(filter)
    }
    svg.append(defs);document.body.append(svg);installed=true
}
export function setPdfReaderPalette(host,dark,keepColors){
    if(!dark){host.style.filter='none';return}
    install()
    host.style.filter='url(#fluffy-reader-pdf-'+(keepColors?'preserve':'sepia')+')'
}
