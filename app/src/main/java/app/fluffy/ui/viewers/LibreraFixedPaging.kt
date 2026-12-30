package app.fluffy.ui.viewers

/** A new vertical key at an already reached border advances exactly one original page. */
internal object LibreraFixedPaging {
    fun atEdge(point:LibreraPanPoint,bounds:LibreraPanBounds,dy:Int,repeated:Boolean):Int {
        if(repeated)return 0
        return when {
            dy<0&&point.y<=-bounds.y -> 1
            dy>0&&point.y>=bounds.y -> -1
            else -> 0
        }
    }
    fun entryY(bounds:LibreraPanBounds,direction:Int)=if(direction<0)-bounds.y else bounds.y
}
