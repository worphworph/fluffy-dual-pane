// Fluffy wrapper around pinned foliate-js, local source only; no native JS bridge.
import './foliate/view.js'
import { openFoliateBook, ReaderStartupError } from './reader-startup.js'
import { setPdfReaderPalette } from './reader-color.js'

const view = document.createElement('foliate-view')
document.body.append(view)
let revision = 0
const state = { ready: false, error: '', phase: 'engine', failure: '', cfi: '', progress: 0, label: '', toc: [], fixed: false,
  searchable: false, busy: false, results: [], searchDone: false }
let searchGeneration = 0
let turnBusy = false
const changed = () => { revision++ }

class RangeFile {
    constructor(name, size, type) { this.name = name; this.size = size; this.type = type }
    slice(start = 0, end = this.size) {
        const from = Math.min(this.size, Math.max(0, start < 0 ? this.size + start : start))
        const to = Math.max(from, Math.min(this.size, end < 0 ? this.size + end : end))
        return { size: to - from, arrayBuffer: async () => {
            const response = await fetch('/slice?start=' + Math.trunc(from) + '&end=' + Math.trunc(to), { cache: 'no-store' })
            if (!response.ok) throw new Error('Reading file range failed: ' + response.status)
            return response.arrayBuffer()
        } }
    }
    arrayBuffer() { return this.slice(0, this.size).arrayBuffer() }
}
const flatten = (items, depth = 0) => (items ?? []).flatMap(item => [
    { label: String(item.label ?? ''), target: String(item.href ?? ''), depth },
    ...flatten(item.subitems, depth + 1)
]).filter(item => item.target)
function style(scale, dark, keepColors = false) {
    document.body.classList.toggle('dark', dark)
    setPdfReaderPalette(view, dark, keepColors)
    if (!view.renderer) return
    if (view.isFixedLayout) {
        view.renderer.setAttribute('zoom', scale <= 1 ? 'fit-page' : String(scale))
    } else {
        // Retain the light document baseline; the native PDF-equivalent matrix
        // transforms the complete rendered page (text and illustrations).
        const bg = '#fff', fg = '#151515'
        view.renderer.setStyles('html{font-size:' + Math.round(scale * 100) + '%!important;background:' + bg +
            '!important;color:' + fg + '!important}body{background:' + bg + '!important;color:' + fg + '!important}')
    }
}
view.addEventListener('external-link', event => event.preventDefault())
view.addEventListener('relocate', event => {
    const detail = event.detail
    state.cfi = typeof detail.cfi === 'string' ? detail.cfi : ''
    state.progress = Number(detail.fraction ?? 0)
    state.label = String(detail.tocItem?.label ?? '')
    changed()
})

async function open(name, size, type, lastLocation, scale, dark, keepColors = false) {
    try {
        await openFoliateBook(view, new RangeFile(name.toLowerCase(), size, type), lastLocation, () => {
            state.fixed = view.isFixedLayout
            state.searchable = !!view.book.sections?.some(section => typeof section.createDocument === 'function')
            state.toc = flatten(view.book.toc)
            if (!state.toc.length) state.toc = (view.book.sections ?? []).map((_, index) =>
                ({ label: String(index + 1), target: '#index:' + index, depth: 0 }))
            style(scale, dark, keepColors)
        }, phase => { state.phase = phase; changed() })
        state.ready = true
        state.phase = 'ready'
    } catch (error) {
        // Only fixed internal categories; no source paths, titles or book contents.
        state.failure = error instanceof ReaderStartupError ? error.code : state.phase === 'reading' ? 'read_failed' : 'page_unavailable'
        state.error = 'open_failed'
        state.phase = 'failed'
    }
    changed()
}
async function turn(direction) {
    if (!state.ready || turnBusy) return
    turnBusy = true
    try { if (direction < 0) await view.prev(); else await view.next() }
    catch (_) { state.error = 'navigation_failed'; changed() }
    finally { turnBusy = false }
}
function pan(dx, dy) {
    if (!state.ready || !view.isFixedLayout || !view.renderer) return
    const renderer = view.renderer
    renderer.scrollBy({ left: dx * renderer.clientWidth, top: dy * renderer.clientHeight, behavior: 'auto' })
}
async function go(target) {
    if (!state.ready) return
    try { await view.goTo(target.startsWith('#index:') ? Number(target.slice(7)) : target) }
    catch (_) { state.error = 'navigation_failed'; changed() }
}
async function find(query) {
    const generation = ++searchGeneration
    state.results = []; state.busy = true; state.searchDone = false; changed()
    try {
        for await (const result of view.search({ query })) {
            if (generation !== searchGeneration) break
            const records = result.subitems ?? (result.cfi ? [result] : [])
            for (const entry of records) {
                if (state.results.length >= 100) break
                const snippet = entry.excerpt
                state.results.push({ target: entry.cfi, label: [snippet?.pre, snippet?.match, snippet?.post].filter(Boolean).join(' ') || result.label || entry.cfi, depth: 0 })
            }
            if (records.length) changed()
            if (state.results.length >= 100) break
        }
    } catch (_) { /* The result list may be empty for image-only books. */ }
    finally { if (generation === searchGeneration) { state.busy = false; state.searchDone = true; changed() } }
}
function cancelSearch() {
    ++searchGeneration
    state.busy = false
    changed()
}
// Android WebView can report a zero percentage-height layout despite a visible,
// nonzero native surface. Bind the document/host to the actual native viewport.
// Values are physical view pixels; page zoom is managed separately by Foliate.
function setViewport(nativeWidth, nativeHeight) {
    const ratio = Number(window.devicePixelRatio) || 1
    if (!Number.isFinite(nativeWidth) || !Number.isFinite(nativeHeight) ||
        nativeWidth <= 0 || nativeHeight <= 0 || ratio <= 0) return false
    const width = Math.max(1, Math.floor(nativeWidth / ratio))
    const height = Math.max(1, Math.floor(nativeHeight / ratio))
    for (const element of [document.documentElement, document.body, view]) {
        element.style.width = width + 'px'
        element.style.height = height + 'px'
    }
    return true
}
function snapshot(previous) {
    return revision === previous ? null : JSON.stringify({ revision, ...state })
}
window.fluffyReader = { open, turn, pan, go, style, find, cancelSearch, snapshot, setViewport }
