package studio.northwindow.workshop.content
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.*
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.*
import com.pico.spatial.sense.base.SemanticLabelType as Label
import com.pico.spatial.sense.mesh.*
import com.pico.spatial.sense.plane.*
import kotlinx.coroutines.*
import kotlin.math.*

internal const val ROOM_PERMISSION="com.picovr.permission.SPATIAL_DATA"
internal enum class SurfaceMode(val label:String){ AUTO("自动"), FLOOR("地面"), TABLE("书桌"), FLOAT("悬浮") }

internal class Floor(private val ctx:Context,private val root:Entity,private val art:RailAssets){
    var holdout by mutableStateOf(false)
        private set
    var depthStatus by mutableStateOf("关闭")
        private set
    private var panel:Entity?=null
    private var furniture=emptyList<Vertex>()
    private fun clearDepth(){
        if(panel!=null){panel?.removeFromParent();art.clearDepthOrder();panel=null}
        furniture=emptyList()
        depthStatus=if(holdout)"请扫描床、沙发或桌子" else "关闭"
    }
    fun toggleHoldout(){
        holdout=!holdout
        if(!holdout){
            if(panel!=null){panel?.removeFromParent();art.clearDepthOrder();panel=null}
            depthStatus="关闭"
        }else attachDepth()
    }
    private fun attachDepth(){
        if(!holdout)return
        if(furniture.isEmpty()){depthStatus="暂无家具网格，请重扫";return}
        try{
            if(panel==null){
                val entity=art.furniture(furniture)
                root.addChild(entity)
                panel=entity
            }
            panel?.enabled=true
            depthStatus="已载入 ${furniture.size/3} 个三角面"
        }catch(e:Exception){
            art.clearDepthOrder()
            holdout=false;depthStatus="设备暂不支持"
            android.util.Log.w(TAG,"Depth holdout",e)
        }
    }
    private val scope=CoroutineScope(Dispatchers.Main.immediate+SupervisorJob())
    private var job:Job?=null
    var floorSite:Site?=null
        private set
    var floorHeight:Float?=null
        private set
    var floorFit:PropFit=PropFit()
        private set
    var tableSite:Site?=null
        private set
    var tableHeight:Float?=null
        private set
    var tableFit:PropFit=PropFit()
        private set
    var decor:RoomDecor?=null
        private set
    private val prefs=ctx.getSharedPreferences("globes",0)
    private var eyeY=1.6f
    var mode by mutableStateOf(SurfaceMode.entries.firstOrNull{it.name==prefs.getString("surface","AUTO")}?:SurfaceMode.AUTO)
        private set
    var scanned by mutableStateOf(false)
        private set
    var scanning by mutableStateOf(false)
        private set
    val site:Site? get()=when(mode){
        SurfaceMode.FLOOR->floorSite
        SurfaceMode.TABLE->tableSite
        SurfaceMode.FLOAT->null
        SurfaceMode.AUTO->floorSite?.takeIf{it.inView(eyeY-(floorHeight?:0f))}
            ?:tableSite?.takeIf{it.inView(eyeY-(tableHeight?:0f))}
    }
    val height:Float? get()=when(mode){
        SurfaceMode.FLOOR->floorHeight
        SurfaceMode.TABLE->tableHeight
        SurfaceMode.FLOAT->null
        SurfaceMode.AUTO->if(site==null)null else if(site===tableSite)tableHeight else floorHeight
    }
    val propFit:PropFit get()=when{
        site===tableSite && tableSite!=null -> tableFit
        site===floorSite && floorSite!=null -> floorFit
        else -> PropFit()
    }
    val isTabletop:Boolean get()=site!=null && site===tableSite
    var status by mutableStateOf("扫描房间")
    var report by mutableStateOf("未确认空地时使用悬浮雪村。环顾地面、墙壁或书桌后扫描。")
    fun authorized()=ctx.checkSelfPermission(ROOM_PERMISSION)==PackageManager.PERMISSION_GRANTED
    fun setSurface(m:SurfaceMode){
        mode=m
        prefs.edit().putString("surface",m.name).apply()
        updateReport()
    }
    private fun updateReport(){
        val s=site
        if(mode==SurfaceMode.FLOAT){report="悬浮雪村 · 无需桌面或地面";return}
        if(mode==SurfaceMode.AUTO && site==null && (floorSite!=null || tableSite!=null)){
            report="落点距视线太远，已改用悬浮雪村。也可手动选择地面或书桌。";return
        }
        if(s!=null){
            val tag=if(isTabletop)"书桌雪村" else "地面雪景"
            report="已锁定$tag · 缩放 ${(100*s.scale).toInt()}% · 地面光环为落点预览"
        }else if(scanned){
            report=when(mode){
                SurfaceMode.TABLE->"未检测到足够大的书桌平面，可切换自动或环顾桌面后重扫"
                else->"未找到完整避障空地，使用悬浮雪村。环顾地面和家具后可重扫。"
            }
        }
    }
    fun scan(){
        if(!authorized() || job?.isActive==true)return
        scanned=false; floorSite=null; floorHeight=null; tableSite=null; tableHeight=null; decor=null
        clearDepth()
        val origin=root.convertPositionTo(Vector3.ZERO,null)
        eyeY=origin.y
        val dir=root.convertPositionTo(Vector3(1f,0f,0f),null)-origin
        job=scope.launch {
            scanning=true
            status="扫描中"
            report="请环顾四周，确保地面、家具或书桌进入视野"
            try {
                PlaneTrackingManager.start()
                val mesh=runCatching {MeshTrackingManager.start()}.isSuccess
                delay(1850)
                val planes=withTimeoutOrNull(3500){runCatching {PlaneTrackingManager.loadAllAnchors().toList()}.getOrDefault(emptyList())}.orEmpty()
                val meshes=if(mesh)withTimeoutOrNull(3500){runCatching {MeshTrackingManager.loadAllAnchors().toList()}.getOrDefault(emptyList())}.orEmpty() else emptyList()
                val floorPlane=planes.filter{it.semantics==Label.FLOOR}.maxByOrNull{it.boundingBoxSize.x*it.boundingBoxSize.y}
                // Derive real floor Y from FLOOR plane vertices, or fallback to lowest horizontal mesh vertices
                val meshFloorY=if(floorPlane==null){
                    val ys=ArrayList<Float>()
                    for(m in meshes){
                        val t=m.transform
                        for(i in m.vertices.indices){
                            if(m.semantics.getOrNull(i)==Label.FLOOR){
                                ys.add((t.quaternion.rotateVector(m.vertices[i])+t.position).y)
                            }
                        }
                    }
                    if(ys.isNotEmpty()){ ys.sort(); ys[ys.size/4] } else null
                }else null
                val base=floorPlane?.let { p->
                    if(p.vertices.isNotEmpty()) p.vertices.map{(p.transform.quaternion.rotateVector(it)+p.transform.position).y}.average().toFloat()
                    else p.transform.position.y
                }?:meshFloorY
                val floor=base?:0f
                val ceiling=planes.filter{it.semantics==Label.CEILING}.minOfOrNull{it.transform.position.y}?:floor+2.7f
                val bestTable=planes.filter{
                    it.semantics==Label.TABLE && it.transform.position.y in (floor+.42f)..(floor+1.15f)
                }.maxByOrNull{it.boundingBoxSize.x*it.boundingBoxSize.y}
                val tableY=bestTable?.let { p->
                    if(p.vertices.isNotEmpty()) p.vertices.map{(p.transform.quaternion.rotateVector(it)+p.transform.position).y}.average().toFloat()
                    else p.transform.position.y
                }
                val map=SnowMap()
                val tableMap=if(tableY!=null)SnowMap() else null
                val faces=ArrayList<Vertex>()
                val labels=setOf(Label.BED,Label.SOFA,Label.TABLE)
                val resultPack=withContext(Dispatchers.Default){
                    fun project(t:Transform,v:Vector3,refY:Float):Vertex {
                        val p=t.quaternion.rotateVector(v)+t.position-origin
                        return Vertex(p.x*dir.x+p.z*dir.z,p.y+origin.y-refY,p.z*dir.x-p.x*dir.z)
                    }
                    for(p in planes){
                        if(p.semantics==Label.CEILING)continue
                        val v=p.vertices.map {project(p.transform,it,floor)}
                        val idx=p.indices
                        if(p.semantics==Label.FLOOR){
                            for(i in 0 until idx.size-2 step 3)map.triangle(v[idx[i]],v[idx[i+1]],v[idx[i+2]],true)
                        }else if(v.isNotEmpty() && idx.size>=3){
                            for(i in 0 until idx.size-2 step 3){
                                val a=v[idx[i]];val b=v[idx[i+1]];val c=v[idx[i+2]]
                                if(minOf(a.y,b.y,c.y)<2.35f && maxOf(a.y,b.y,c.y)>.05f)
                                    map.triangle(a,b,c,false)
                            }
                        }else if(v.isNotEmpty() && v.minOf{it.y}<2.35f && v.maxOf{it.y}>.05f){
                            map.obstacle(v.minOf{it.x},v.minOf{it.z},v.maxOf{it.x},v.maxOf{it.z})
                        }else if(v.isEmpty()){
                            val c=project(p.transform,Vector3.ZERO,floor)
                            val r=hypot(p.boundingBoxSize.x,p.boundingBoxSize.y)/2
                            map.obstacle(c.x-r,c.z-r,c.x+r,c.z+r)
                        }
                        // Tabletop snow village mapping
                        if(tableMap!=null && tableY!=null){
                            val tv=p.vertices.map {project(p.transform,it,tableY)}
                            if(p.semantics==Label.TABLE && abs(p.transform.position.y-tableY)<.08f && idx.size>=3){
                                for(i in 0 until idx.size-2 step 3)tableMap.triangle(tv[idx[i]],tv[idx[i+1]],tv[idx[i+2]],true)
                            }else if(p.semantics!=Label.FLOOR && p.semantics!=Label.TABLE && tv.isNotEmpty() && idx.size>=3){
                                for(i in 0 until idx.size-2 step 3){
                                    val a=tv[idx[i]];val b=tv[idx[i+1]];val c=tv[idx[i+2]]
                                    if(minOf(a.y,b.y,c.y)<1.1f && maxOf(a.y,b.y,c.y)>.03f)
                                        tableMap.triangle(a,b,c,false)
                                }
                            }
                        }
                    }
                    for(m in meshes){
                        val v=m.vertices.map{project(m.transform,it,floor)}
                        val idx=m.indices
                        for(i in 0 until idx.size-2 step 3){
                            val a=v[idx[i]];val b=v[idx[i+1]];val c=v[idx[i+2]]
                            val low=minOf(a.y,b.y,c.y);val high=maxOf(a.y,b.y,c.y)
                            if(high>.04f && faces.size<60000 && (0..2).all{m.semantics.getOrNull(idx[i+it]) in labels}){
                                for(p in listOf(a,b,c))faces.add(Vertex(p.x,p.y+floor-origin.y,p.z))
                            }
                            if(low>2.4f || high<-.04f)continue
                            val level=high<.055f && low>-.055f
                            if(level && (base!=null || m.semantics.getOrNull(idx[i])==Label.FLOOR))
                                map.triangle(a,b,c,true)
                            else if(high>=.055f)map.triangle(a,b,c,false)
                        }
                        if(tableMap!=null && tableY!=null){
                            val tv=m.vertices.map{project(m.transform,it,tableY)}
                            for(i in 0 until idx.size-2 step 3){
                                val a=tv[idx[i]];val b=tv[idx[i+1]];val c=tv[idx[i+2]]
                                val low=minOf(a.y,b.y,c.y);val high=maxOf(a.y,b.y,c.y)
                                if(low<1.0f && high>.045f)tableMap.triangle(a,b,c,false)
                            }
                        }
                    }
                    // A bare floor plane cannot tell us whether the room has been mapped.
                    val mapped=meshes.any{it.indices.isNotEmpty()} || planes.any{it.semantics !in listOf(Label.FLOOR,Label.CEILING,Label.WALL)}
                    val ceilLimit=((ceiling-floor-.14f)/2.59f).coerceIn(0f,1f)
                    val fullSite=if(mapped) map.choose(0f,ceilLimit) else null
                    val fSite=fullSite ?: if(mapped) map.chooseCompact(0f,ceilLimit) else null
                    val fFit=fSite?.let { map.fitProps(it,compact=fullSite==null) } ?: PropFit()
                    val tSite=if(tableMap!=null && tableY!=null)
                        tableMap.chooseTable(0f,((ceiling-tableY-.12f)/2.59f).coerceIn(0f,.40f))
                    else null
                    val tFit=tSite?.let { tableMap!!.fitProps(it,compact=true) } ?: PropFit()
                    // Extract 360-degree real-room anchors: walls/windows, ceiling height, and bed/sofa/cabinet/table edges
                    val ceilH=(ceiling-floor).coerceIn(2.15f,3.4f)
                    val wallSpots=mutableListOf<WallSpot>()
                    val furnSpots=mutableListOf<EdgeSpot>()
                    for(p in planes){
                        val v=p.vertices.map { project(p.transform,it,floor) }
                        if(v.isEmpty())continue
                        val cx=v.map{it.x}.average().toFloat()
                        val cy=v.map{it.y}.average().toFloat()
                        val cz=v.map{it.z}.average().toFloat()
                        val dist=hypot(cx,cz)
                        if(dist<.55f || dist>4.2f)continue
                        val yaw=atan2(-cx,-cz)*180f/PI.toFloat()
                        if(p.semantics==Label.WALL || p.semantics==Label.WINDOW){
                            val fnWorld=p.transform.quaternion.rotateVector(Vector3(0f,0f,1f))
                            val fnLocalX=fnWorld.x*dir.x+fnWorld.z*dir.z
                            val fnLocalZ=fnWorld.z*dir.x-fnWorld.x*dir.z
                            val ws=computeWallSpot(v,p.indices,fnLocalX to fnLocalZ,ceilH,p.semantics==Label.WINDOW)
                            if(ws!=null){
                                val ang=atan2(ws.z,ws.x)
                                if(wallSpots.size<4 && wallSpots.none { abs(atan2(sin(ang-atan2(it.z,it.x)),cos(ang-atan2(it.z,it.x))))<.78f }){
                                    wallSpots.add(ws)
                                }
                            }
                        }else if(p.semantics in listOf(Label.CABINET,Label.TABLE)){
                            val topY=v.maxOf{it.y}
                            if(topY in .28f..1.25f && furnSpots.size<3 &&
                                furnSpots.none { hypot(it.x-cx,it.z-cz)<.85f }){
                                // Place softly along the side/edge facing the user so it sits flush without blocking center
                                val support=SnowMap()
                                for(i in 0 until p.indices.size-2 step 3){
                                    val tri=(0..2).map{v[p.indices[i+it]]}
                                    if(tri.all{abs(it.y-topY)<.03f})support.triangle(tri[0],tri[1],tri[2],true)
                                }
                                if(support.supportsLamp(cx,cz))furnSpots.add(EdgeSpot(cx,topY+.005f,cz,yaw))
                            }
                        }
                    }
                    val roomDecor=RoomDecor(ceilH,wallSpots,furnSpots)
                    Triple(fSite to fFit, tSite to tFit, roomDecor)
                }
                furniture=faces;attachDepth()
                val (fRes,fFit)=resultPack.first
                val (tRes,tFit)=resultPack.second
                val dRes=resultPack.third
                val st=map.stats()
                android.util.Log.i(TAG,"Room scan planes=${planes.size} meshes=${meshes.size} ceil=${"%.2f".format(ceiling-floor)}m free=${"%.2f".format(st.freeArea)}m2 walls=${dRes.walls.size} furn=${dRes.furniture.size} floorScale=${fRes?.scale?:-1f} gifts=${fFit.gifts.count{it!=null}} tableScale=${tRes?.scale?:-1f}")
                decor=dRes
                if(base!=null)floorHeight=floor
                if(fRes!=null && fRes.scale>=.30f){floorSite=fRes;floorHeight=floor;floorFit=fFit}
                if(tRes!=null && tRes.scale>=.12f && tableY!=null){tableSite=tRes;tableHeight=tableY;tableFit=tFit}
                scanned=true
                status="重扫房间"
                if(site!=null){
                    val tag=if(isTabletop)"书桌雪村" else "地面雪景"
                    report="已找到候选区域 · $tag · 空地约 ${"%.1f".format(st.freeArea)}m² · 缩放 ${(100*site!!.scale).toInt()}%"
                }else updateReport()
            }catch(e:CancellationException){throw e}
            catch(e:Exception){status="重试扫描";report="空间数据不可用，使用悬浮雪村";android.util.Log.w(TAG,"Room scan",e)}
            finally{scanning=false;runCatching{MeshTrackingManager.stop()};runCatching{PlaneTrackingManager.stop()}}
        }
    }
    fun invalidate(){clearDepth();job?.cancel();scanning=false;floorSite=null;floorHeight=null;tableSite=null;tableHeight=null;decor=null;scanned=false;status="扫描房间";report="已召回，重新扫描可适配当前朝向"}
    fun close(){clearDepth();scope.cancel()}
}
