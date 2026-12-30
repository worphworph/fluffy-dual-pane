package app.fluffy.ui.viewers

/** Global Librera hold velocity; 100% is the unchanged existing speed. */
internal object LibreraScrollSpeed {
    const val DEFAULT = 100
    const val MIN = 50
    const val MAX = 250
    const val STEP = 25
    fun normalize(value:Int)=((value.coerceIn(MIN,MAX)+STEP/2)/STEP*STEP).coerceIn(MIN,MAX)
    fun stepDurationMs(value:Int)=((12000+normalize(value)/2)/normalize(value)).coerceAtLeast(1)
}
