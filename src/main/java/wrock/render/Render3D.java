package wrock.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Batched 3D overlay renderer: boxes, filled boxes and lines in world space.
 *
 * <p>Follows Fabric's documented 1.21.11 custom-pipeline pattern
 * (docs.fabricmc.net/1.21.11/develop/rendering/world): vertices go into a {@link BufferBuilder}
 * during the frame, are uploaded to a {@link MappableRingBuffer}, then drawn with one
 * {@link RenderPass} on the main render target.</p>
 *
 * <p><b>One draw per layer:</b> everything every module adds goes into four batches (lines and
 * translucent quads, each depth-tested or see-through), so twenty modules still cost at most
 * four draw calls. "Through walls" is a pipeline with {@code NO_DEPTH_TEST}, a scoped state
 * that never leaks into vanilla rendering.</p>
 *
 * <p>Vertices are written camera-relative (world minus camera, in double precision first), so
 * there's no float jitter far from 0,0. Callers cull with {@link Projection#visible} before
 * adding.</p>
 */
public final class Render3D {
    /** Pipelines: vanilla LINES for depth-tested lines; three of ours for the rest. */
    private static final RenderPipeline LINES = RenderPipelines.LINES;
    private static final RenderPipeline LINES_XRAY = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("wrock", "pipeline/lines_through_walls"))
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .build());
    private static final RenderPipeline QUADS = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("wrock", "pipeline/quads"))
            .withCull(false)
            .build());
    private static final RenderPipeline QUADS_XRAY = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("wrock", "pipeline/quads_through_walls"))
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .build());

    static {
        // With a shader pack on, Iris must know which pack program draws each custom pipeline.
        IrisCompat.assign(LINES_XRAY, "LINES");
        IrisCompat.assign(QUADS, "BASIC");
        IrisCompat.assign(QUADS_XRAY, "BASIC");
    }

    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    private static final class Batch {
        final RenderPipeline pipeline;
        final ByteBufferBuilder allocator = new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE);
        BufferBuilder builder;
        MappableRingBuffer vertices;
        int count;

        Batch(RenderPipeline pipeline) {
            this.pipeline = pipeline;
        }

        BufferBuilder builder() {
            if (builder == null) {
                builder = new BufferBuilder(allocator, pipeline.getVertexFormatMode(), pipeline.getVertexFormat());
            }
            count++;
            return builder;
        }
    }

    private final Batch lines = new Batch(LINES);
    private final Batch linesXray = new Batch(LINES_XRAY);
    private final Batch quads = new Batch(QUADS);
    private final Batch quadsXray = new Batch(QUADS_XRAY);
    private final Batch[] batches = {quads, quadsXray, lines, linesXray};
    private double cx, cy, cz;
    private float lineWidth = 2.5f;
    private int drawCalls;
    private int primitives;

    /** Starts a frame at camera position (cx, cy, cz). */
    public void begin(double cx, double cy, double cz) {
        this.cx = cx;
        this.cy = cy;
        this.cz = cz;
        this.lineWidth = Minecraft.getInstance().getWindow().getAppropriateLineWidth();
        drawCalls = 0;
        primitives = 0;
    }

    /** @return draw calls issued by the last {@link #end()} (for the profiler / tests) */
    public int lastDrawCalls() { return drawCalls; }

    /** @return lines + quads added in the last frame */
    public int lastPrimitives() { return primitives; }

    // ---------------------------------------------------------------- primitives

    /** A line segment. */
    public void line(double x1, double y1, double z1, double x2, double y2, double z2, int argb, boolean throughWalls) {
        BufferBuilder b = (throughWalls ? linesXray : lines).builder();
        float ax = (float) (x1 - cx), ay = (float) (y1 - cy), az = (float) (z1 - cz);
        float bx = (float) (x2 - cx), by = (float) (y2 - cy), bz = (float) (z2 - cz);
        float dx = bx - ax, dy = by - ay, dz = bz - az;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-6f) {
            return;
        }
        dx /= len;
        dy /= len;
        dz /= len;
        b.addVertex(ax, ay, az).setColor(argb).setNormal(dx, dy, dz).setLineWidth(lineWidth);
        b.addVertex(bx, by, bz).setColor(argb).setNormal(dx, dy, dz).setLineWidth(lineWidth);
        primitives++;
    }

    /** Wireframe box (12 edges). */
    public void box(double x1, double y1, double z1, double x2, double y2, double z2, int argb, boolean throughWalls) {
        line(x1, y1, z1, x2, y1, z1, argb, throughWalls);
        line(x1, y1, z2, x2, y1, z2, argb, throughWalls);
        line(x1, y1, z1, x1, y1, z2, argb, throughWalls);
        line(x2, y1, z1, x2, y1, z2, argb, throughWalls);
        line(x1, y2, z1, x2, y2, z1, argb, throughWalls);
        line(x1, y2, z2, x2, y2, z2, argb, throughWalls);
        line(x1, y2, z1, x1, y2, z2, argb, throughWalls);
        line(x2, y2, z1, x2, y2, z2, argb, throughWalls);
        line(x1, y1, z1, x1, y2, z1, argb, throughWalls);
        line(x2, y1, z1, x2, y2, z1, argb, throughWalls);
        line(x1, y1, z2, x1, y2, z2, argb, throughWalls);
        line(x2, y1, z2, x2, y2, z2, argb, throughWalls);
    }

    /** Translucent filled box (6 faces). */
    public void filledBox(double x1, double y1, double z1, double x2, double y2, double z2, int argb, boolean throughWalls) {
        BufferBuilder b = (throughWalls ? quadsXray : quads).builder();
        float a = (float) (x1 - cx), c = (float) (y1 - cy), e = (float) (z1 - cz);
        float bb = (float) (x2 - cx), d = (float) (y2 - cy), f = (float) (z2 - cz);
        quad(b, a, c, f, bb, c, f, bb, d, f, a, d, f, argb);      // south (+z)
        quad(b, bb, c, e, a, c, e, a, d, e, bb, d, e, argb);      // north
        quad(b, a, c, e, a, c, f, a, d, f, a, d, e, argb);        // west
        quad(b, bb, c, f, bb, c, e, bb, d, e, bb, d, f, argb);    // east
        quad(b, a, d, f, bb, d, f, bb, d, e, a, d, e, argb);      // top
        quad(b, a, c, e, bb, c, e, bb, c, f, a, c, f, argb);      // bottom
        primitives += 6;
    }

    /** A flat horizontal square at height y (chunk/hole highlights). */
    public void flatSquare(double x1, double y, double z1, double x2, double z2, int argb, boolean throughWalls) {
        BufferBuilder b = (throughWalls ? quadsXray : quads).builder();
        float a = (float) (x1 - cx), yy = (float) (y - cy), e = (float) (z1 - cz);
        float bb = (float) (x2 - cx), f = (float) (z2 - cz);
        quad(b, a, yy, f, bb, yy, f, bb, yy, e, a, yy, e, argb);
        primitives++;
    }

    private static void quad(BufferBuilder b, float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4, int argb) {
        b.addVertex(x1, y1, z1).setColor(argb);
        b.addVertex(x2, y2, z2).setColor(argb);
        b.addVertex(x3, y3, z3).setColor(argb);
        b.addVertex(x4, y4, z4).setColor(argb);
    }

    // ---------------------------------------------------------------- drawing

    /** Uploads and draws every non-empty batch (quads first, then lines on top). */
    public void end() {
        for (Batch b : batches) {
            if (b.builder == null) {
                continue;
            }
            MeshData mesh = b.builder.build();
            b.builder = null;
            b.count = 0;
            if (mesh == null) {
                continue;
            }
            draw(b, mesh);
            drawCalls++;
        }
    }

    private void draw(Batch b, MeshData mesh) {
        MeshData.DrawState state = mesh.drawState();
        VertexFormat format = state.format();
        int size = state.vertexCount() * format.getVertexSize();
        if (b.vertices == null || b.vertices.size() < size) {
            if (b.vertices != null) {
                b.vertices.close();
            }
            b.vertices = new MappableRingBuffer(() -> "wrock overlay " + b.pipeline.getLocation(),
                    GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, Math.max(size, 64 * 1024));
        }
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        try (GpuBuffer.MappedView view = encoder.mapBuffer(b.vertices.currentBuffer().slice(0, mesh.vertexBuffer().remaining()), false, true)) {
            MemoryUtil.memCopy(mesh.vertexBuffer(), view.data());
        }
        GpuBuffer indices;
        VertexFormat.IndexType indexType;
        if (b.pipeline.getVertexFormatMode() == VertexFormat.Mode.QUADS) {
            mesh.sortQuads(b.allocator, RenderSystem.getProjectionType().vertexSorting());
            indices = b.pipeline.getVertexFormat().uploadImmediateIndexBuffer(mesh.indexBuffer());
            indexType = mesh.drawState().indexType();
        } else {
            RenderSystem.AutoStorageIndexBuffer seq = RenderSystem.getSequentialBuffer(b.pipeline.getVertexFormatMode());
            indices = seq.getBuffer(state.indexCount());
            indexType = seq.type();
        }
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .writeTransform(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        var target = Minecraft.getInstance().getMainRenderTarget();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "wrock overlay", target.getColorTextureView(), OptionalInt.empty(),
                target.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(b.pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setVertexBuffer(0, b.vertices.currentBuffer());
            pass.setIndexBuffer(indices, indexType);
            pass.drawIndexed(0, 0, state.indexCount(), 1);
        }
        b.vertices.rotate();
        mesh.close();
    }

    /** Frees GPU/CPU buffers (GameRenderer close). */
    public void close() {
        for (Batch b : batches) {
            b.allocator.close();
            if (b.vertices != null) {
                b.vertices.close();
                b.vertices = null;
            }
        }
    }
}
