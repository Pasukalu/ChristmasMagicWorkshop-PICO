package studio.northwindow.workshop.content

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal const val TAG = "SnowWorkshop"

internal val Entity.pose: TransformComponent
    get() = checkNotNull(components[TransformComponent::class.java])

internal fun Entity.move(x: Float, y: Float, z: Float): Entity = apply {
    pose.setPosition(Vector3(x, y, z))
}

internal fun Entity.rotate(pitch: Float = 0f, yaw: Float = 0f, roll: Float = 0f): Entity = apply {
    pose.setEulerAngles(EulerAngles(pitch, yaw, roll))
}

internal fun Entity.size(s: Float): Entity = apply { pose.setScaleVector(Vector3(s)) }

/**
 * A mesh arrives as one native-order vertex stream and a triangle list. We keep
 * resource ownership with the Stage. No global resources survive leaving the car.
 * The stream layout is shared with tools/mesh.py.
 */
internal class RailAssets(context: Context) {
    private val assets = context.assets
    private val compiled by lazy { assets.list("rail")?.toSet().orEmpty() }
    private val meshes = linkedMapOf<String, MeshResource>()
    private val materials = mutableMapOf<String, UnlitMaterial>()
    private val textures = mutableMapOf<String, TextureResource>()
    private val shapes = mutableMapOf<Vector3, ShapeResource>()
    val physics by lazy { PhysicsMaterialResource() }
    var triangles = 0
        private set

    suspend fun prepare(keys: List<String>, images: List<String>) = withContext(Dispatchers.IO) {
        for (key in keys.map { if (it == "half1") "half0" else it }.distinct()) {
            if (key in meshes) continue
            val bytes = assets.open("rail/$key.rail").use { it.readBytes() }
            meshes[key] = decode(key, bytes)
        }
        // Bound native uploads and update the material lookup only on this coroutine.
        val pending = images.map(::textureKey).distinct().filterNot(textures::containsKey)
        for (batch in pending.chunked(4)) {
            val loaded = batch.map { image -> async { loadTexture(image) } }.awaitAll()
            batch.forEachIndexed { i, image -> textures[image] = loaded[i] }
        }
        Log.i(TAG, "Loaded ${meshes.size} batches, $triangles triangles, ${textures.size} textures")
    }

    private suspend fun loadTexture(image: String): TextureResource {
        val begin = android.os.SystemClock.uptimeMillis()
        val texture = try {
            val ext = if ("$image.ktx" in compiled) "ktx" else "png"
            TextureResource.load("rail/$image.$ext", LoadType.FROM_ASSETS, TextureCreateOption().apply {
                mipmapMode = TextureMipmapMode.NONE
            })
        } catch (failure: ResourceLoadingException) {
            Log.w(TAG, "Using bitmap decoder for $image", failure)
            val fallback=if ("$image.webp" in compiled) "webp" else "png"
            val bmp = assets.open("rail/$image.$fallback").use { BitmapFactory.decodeStream(it) }
            TextureResource.create(checkNotNull(bmp))
        }
        val elapsed = android.os.SystemClock.uptimeMillis() - begin
        if (elapsed >= 50) Log.i(TAG, "Slow texture $image in ${elapsed}ms")
        return texture
    }

    private val depthTargets=mutableListOf<Entity>()
    private val depthGroup by lazy {DrawOrderGroup.create()}
    private var serial=0
    fun clearDepthOrder(){
        depthTargets.forEach{it.components.remove(DrawOrderGroupComponent::class.java)}
    }
    fun furniture(points:List<Vertex>):ModelEntity{
        val data=ByteBuffer.allocate(36+40*points.size).order(ByteOrder.LITTLE_ENDIAN)
        data.putInt(0x31544d4e).putInt(points.size).putInt(points.size)
        for(axis in listOf<(Vertex)->Float>({it.x},{it.y},{it.z})){
            val low=points.minOf(axis);val high=points.maxOf(axis)
            data.putFloat((low+high)*.5f)
        }
        for(axis in listOf<(Vertex)->Float>({it.x},{it.y},{it.z}))
            data.putFloat((points.maxOf(axis)-points.minOf(axis))*.5f+.001f)
        points.forEach{p->
            data.putFloat(p.x).putFloat(p.y).putFloat(p.z).putFloat(0f).putFloat(0f)
            repeat(4){data.putFloat(1f)}
        }
        points.indices.forEach{data.putInt(it)}
        // FADE with zero opacity leaves the passthrough unchanged. Request depth before moving models.
        val mat=material(blend=BlendingMode.FADE,unique="holdout").apply{
            setOpacity(0f);setDepthTest(true);setDepthWrite(true)
        }
        val entity=ModelEntity(decode("holdout${++serial}",data.array()),mat)
        entity.components.set(DrawOrderGroupComponent(depthGroup,0))
        depthTargets.forEach{it.components.set(DrawOrderGroupComponent(depthGroup,1))}
        return entity
    }

    private fun decode(key: String, bytes: ByteArray): MeshResource {
        val stream = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        check(stream.int == 0x31544d4e) { "Unexpected geometry format in $key" }
        val nv = stream.int
        val ni = stream.int
        val bounds = BoundingBox(
            Vector3(stream.float, stream.float, stream.float),
            Vector3(stream.float, stream.float, stream.float)
        )
        val begin = stream.position()
        val vertexBytes = nv * 36
        val indexBytes = ni * 4
        check(nv > 0 && ni > 0 && ni % 3 == 0 && bytes.size == begin + vertexBytes + indexBytes)
        triangles += ni / 3
        val descriptor = RawMeshDescriptorBuilder().use { b ->
            b.streamLayout(RawMeshStreamLayout(bufferSlot = 0, stride = 36))
                .streamAttribute(RawMeshStreamAttribute(MeshVertexAttribute.POSITION, MeshVertexAttributeType.FLOAT3))
                .streamAttribute(RawMeshStreamAttribute(MeshVertexAttribute.UV0, MeshVertexAttributeType.FLOAT2, recordByteOffset = 12))
                .streamAttribute(RawMeshStreamAttribute(MeshVertexAttribute.COLOR, MeshVertexAttributeType.FLOAT4, recordByteOffset = 20))
                .vertexCount(nv).indexCount(ni).indexType(MeshIndexSizeType.UNSIGNED_INT)
                .isDynamic(false).boundingBox(bounds)
                .addSubMesh(0, ni, 0, key, PrimitiveType.TRIANGLES)
                .build()
        }
        return descriptor.use { desc ->
            RawMesh.create(desc).use { raw ->
                check(raw.populateVertexBuffer(0) { dst ->
                    dst.put(bytes, begin, vertexBytes)
                    true
                })
                check(raw.populateIndicesBuffer { dst ->
                    dst.put(bytes, begin + vertexBytes, indexBytes)
                    true
                })
                MeshResource.createWithRawMesh(raw, key)
            }
        }
    }

    // These aliases are byte-identical in the source assets. Bind each native resource once.
    private fun textureKey(key: String) = if (key == "vision3") "reveal0" else key

    private val retained = mutableListOf<TextureResource>()

    // The SDK releases the old image as soon as a material is re-inked. Pin
    // all interchangeable maps before the very first binding, including the
    // default guide, first letter, and settings page on a resumed journey.
    fun retainPrints(names: List<String>) {
        check(retained.isEmpty())
        for (key in names.map(::textureKey).distinct()) {
            val map=textures.getValue(textureKey(key))
            map.toGlobal()
            retained.add(map)
        }
    }

    fun close() {
        retained.forEach { it.close() }
        retained.clear()
    }

    fun ink(material: UnlitMaterial, key: String) {
        material.setBaseColorTexture(textures.getValue(textureKey(key)))
    }

    fun material(texture: String = "", blend: BlendingMode = BlendingMode.OPAQUE,
                 unique: String = ""): UnlitMaterial =
        materials.getOrPut("$texture|$blend|$unique") {
            UnlitMaterial.create(blend).apply {
                setBaseColor(Color4.WHITE)
                setApplyToneMapping(true)
                setCullingMode(MaterialCullingMode.NONE)
                if (texture.isNotEmpty()) setBaseColorTexture(textures.getValue(textureKey(texture)))
                if (blend == BlendingMode.ADD || blend == BlendingMode.FADE) setDepthWrite(false)
            }
        }

    fun model(id: String, parent: Entity, texture: String = "",
              blend: BlendingMode = BlendingMode.OPAQUE, mat: UnlitMaterial? = null): ModelEntity {
        val m = ModelEntity(meshes.getValue(if (id == "half1") "half0" else id), mat ?: material(texture, blend))
        m.setName(id)
        if(id in listOf("engine","drivers","bellbody","bellhead","belleyes","bellhoof","jingle","flake"))
            depthTargets.add(m)
        parent.addChild(m)
        return m
    }

    fun hit(entity: Entity, width: Float, height: Float, depth: Float, hover: Boolean = true) {
        val extents = Vector3(width, height, depth)
        val shape = shapes.getOrPut(extents) { ShapeResource.createBox(extents) }
        entity.components.set(CollisionComponent(listOf(shape), physics))
        entity.components.set(InteractableComponent())
        if (hover) entity.components.set(HoverEffectComponent())
    }
}










