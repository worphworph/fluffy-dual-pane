// Narrow startup state machine for Foliate. No playback/navigation or styling changes after ready.
export class ReaderStartupError extends Error {
    constructor(code) { super(code); this.code = code }
}

export function firstLinearSection(sections) {
    return (sections ?? []).findIndex(section => section.linear !== 'no')
}

function contentReady(view) {
    return (view.renderer?.getContents?.() ?? []).some(({ doc }) => {
        if (!doc?.documentElement || doc.URL === 'about:blank') return false
        return !!doc.body || doc.documentElement.localName === 'svg'
    })
}

async function bounded(operation, timeoutMs, code) {
    let timer
    try {
        return await Promise.race([
            Promise.resolve().then(operation),
            new Promise((_, reject) => { timer = setTimeout(() => reject(new ReaderStartupError(code)), timeoutMs) })
        ])
    } finally { clearTimeout(timer) }
}

/** Preserve a valid saved CFI; only fall back on an invalid or unsuccessfully resolved saved location. */
export async function openFoliateBook(view, file, lastLocation, prepare, phase, timeoutMs = 20000) {
    phase('reading')
    await bounded(() => view.open(file), timeoutMs, 'read_timeout')
    const first = firstLinearSection(view.book?.sections)
    if (first < 0) throw new ReaderStartupError('no_section')
    prepare()
    phase('first_page')

    const resolved = lastLocation ? view.resolveNavigation(lastLocation) : null
    if (resolved && Number.isInteger(resolved.index) && resolved.index >= 0 && resolved.index < view.book.sections.length) {
        try {
            await bounded(() => view.init({ lastLocation }), timeoutMs, 'page_timeout')
            if (contentReady(view)) return
        } catch (error) {
            // Never start a second navigation while a timed-out operation may still be active.
            if (error instanceof ReaderStartupError) throw error
        }
    }
    // goTo accepts a numeric section index (including zero), and updates Foliate history.
    const target = await bounded(() => view.goTo(first), timeoutMs, 'page_timeout')
    if (!target || !contentReady(view)) throw new ReaderStartupError('page_unavailable')
}
