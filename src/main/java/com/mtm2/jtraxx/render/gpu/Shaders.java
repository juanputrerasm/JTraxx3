package com.mtm2.jtraxx.render.gpu;

/** The GLSL of the view. World units: 64 a cell across, 3 a height step up. */
final class Shaders {
    private Shaders() {
    }

    /** Texture lookup by layer code, the fog, and the display gamma. */
    private static final String COMMON = """
            #version 330 core
            uniform sampler2DArray tiles0, tiles1, tiles2, tiles3;
            uniform float invGamma;
            uniform isampler2D animated;
            uniform vec4 fogColor;
            uniform vec2 fogReach;
            out vec4 outColor;

            vec4 tileWith(int code, vec2 uv, vec2 dx, vec2 dy) {
                if (code >= 0x40000) code = texelFetch(animated, ivec2(code - 0x40000, 0), 0).r;
                vec3 at = vec3(uv, float(code & 0xFFFF));
                vec4 c;
                switch (code >> 16) {
                    case 0: c = textureGrad(tiles0, at, dx, dy); break;
                    case 1: c = textureGrad(tiles1, at, dx, dy); break;
                    case 2: c = textureGrad(tiles2, at, dx, dy); break;
                    default: c = textureGrad(tiles3, at, dx, dy); break;
                }
                // Holes are transparent black; dividing by the alpha keeps them from darkening the edge.
                return vec4(c.rgb / max(c.a, 0.001), c.a);
            }

            vec4 tile(int code, vec2 uv) {
                return tileWith(code, uv, dFdx(uv), dFdy(uv));
            }

            // The arrays clamp at their edges; the slopes come from before the cut, so no seam shows.
            vec4 repeated(int code, vec2 uv) {
                return tileWith(code, fract(uv), dFdx(uv), dFdy(uv));
            }

            vec3 faded(vec3 c, vec3 world, vec3 eye) {
                return mix(c, fogColor.rgb, fogColor.a * smoothstep(fogReach.x, fogReach.y, length(world.xy - eye.xy)));
            }

            vec4 display(vec3 c) {
                return vec4(pow(clamp(c, 0.0, 1.0), vec3(invGamma)), 1.0);
            }
            """;

    static final String TERRAIN_VERTEX = """
            #version 330 core
            uniform mat4 viewProjection;
            uniform sampler2D heights;
            uniform sampler2D lights;
            uniform isampler2D cells;
            uniform ivec2 chunk;
            uniform int gridSize;
            out vec3 world;
            out vec2 uv;
            out float light;
            flat out ivec4 cellData;

            const ivec2 CORNER[4] = ivec2[4](ivec2(0, 0), ivec2(1, 0), ivec2(1, 1), ivec2(0, 1));
            // The diagonal turns with every cell, as InterpolateRawAtPoint splits them.
            const int EVEN[6] = int[6](0, 1, 2, 0, 2, 3);
            const int ODD[6] = int[6](0, 1, 3, 1, 2, 3);

            // PolyTextureAlignment: mirror bits 12 and 13, then the quarter turns in 14 and 15.
            vec2 tileCorner(int corner, int word, int side) {
                int b = corner;
                if ((word & 0x1000) != 0) b = (3 - b) & 3;
                if ((word & 0x2000) != 0) b = (1 - b) & 3;
                b = (((word >> 14) & 3) + b) & 3;
                float near = 2.0, far = side >= 256 ? 253.0 : 62.0, size = side >= 256 ? 256.0 : 64.0;
                return vec2(b == 1 || b == 2 ? far : near, b < 2 ? far : near) / size;
            }

            void main() {
                ivec2 cell = chunk + ivec2((gl_VertexID / 6) % 32, gl_VertexID / 192);
                int corner = ((cell.x + cell.y) & 1) == 0 ? EVEN[gl_VertexID % 6] : ODD[gl_VertexID % 6];
                ivec2 at = cell + CORNER[corner];
                ivec2 sampleAt = min(at, ivec2(gridSize - 1));
                world = vec3(vec2(at) * 64.0, texelFetch(heights, sampleAt, 0).r);
                light = texelFetch(lights, sampleAt, 0).r;
                cellData = texelFetch(cells, cell, 0);
                uv = tileCorner(corner, cellData.g, cellData.b);
                gl_Position = viewProjection * vec4(world, 1.0);
                if (cell.x >= gridSize || cell.y >= gridSize) gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
            }
            """;

    static final String TERRAIN_FRAGMENT = COMMON + """
            in vec3 world;
            in vec2 uv;
            in float light;
            flat in ivec4 cellData;
            uniform vec3 eye;
            uniform bool textured;
            uniform bool showLight;
            uniform vec4 gridColor;
            uniform float gridWidth;
            uniform float waterZ;
            uniform float reach;
            uniform bool roundReach;

            void main() {
                if (reach > 0.0) {
                    vec2 away = abs(world.xy - eye.xy);
                    if ((roundReach ? length(away) : max(away.x, away.y)) > reach) discard;
                }
                vec3 c = vec3(0.0);
                if (textured) {
                    c = cellData.r >= 0
                        ? tile(cellData.r, uv).rgb
                        : vec3((cellData.a >> 16) & 255, (cellData.a >> 8) & 255, cellData.a & 255) / 255.0;
                    c *= showLight ? light : 1.0;
                }
                if (world.z < waterZ - 0.01) c = mix(c, vec3(44.0, 109.0, 255.0) / 255.0, 0.35);
                if (gridColor.a > 0.0) {
                    vec2 g = world.xy / 64.0;
                    vec2 lineAt = abs(fract(g - 0.5) - 0.5) / max(fwidth(g), vec2(1e-6));
                    float line = 1.0 - smoothstep(gridWidth * 0.5 - 0.5, gridWidth * 0.5 + 0.5, min(lineAt.x, lineAt.y));
                    c = mix(c, gridColor.rgb, line * gridColor.a);
                }
                outColor = display(faded(c, world, eye));
            }
            """;

    private static final String INSTANCE = """
            layout(location = 4) in mat4 model;
            layout(location = 8) in vec4 tint;
            """;

    static final String MESH_VERTEX = """
            #version 330 core
            layout(location = 0) in vec3 position;
            layout(location = 1) in vec2 texturePosition;
            layout(location = 2) in float layer;
            layout(location = 3) in vec3 vertexColor;
            """ + INSTANCE + """
            uniform mat4 viewProjection;
            out vec3 world;
            out vec2 uv;
            out vec3 color;
            flat out int code;

            void main() {
                vec4 at = model * vec4(position, 1.0);
                world = at.xyz;
                uv = texturePosition;
                code = int(layer);
                color = mix(vertexColor, tint.rgb, tint.a);
                gl_Position = viewProjection * at;
            }
            """;

    static final String MESH_FRAGMENT = COMMON + """
            in vec3 world;
            in vec2 uv;
            in vec3 color;
            flat in int code;
            uniform vec3 eye;
            uniform bool repeats;

            void main() {
                vec3 c = color;
                if (code >= 0) {
                    vec4 t = repeats ? repeated(code, uv) : tile(code, uv);
                    if (t.a < 0.5) discard;
                    c *= t.rgb;
                }
                outColor = display(faded(c, world, eye));
            }
            """;

    /** Lines of a set width in pixels, pulled a little towards the eye so the faces they edge do not hide them. */
    static final String LINE_VERTEX = """
            #version 330 core
            layout(location = 0) in vec3 start;
            layout(location = 1) in vec3 end;
            layout(location = 2) in vec3 vertexColor;
            """ + INSTANCE + """
            uniform mat4 viewProjection;
            uniform vec2 viewport;
            uniform float lineWidth;
            uniform float nearPlane;
            uniform vec2 depthTerms;
            out vec3 color;

            void main() {
                vec4 a = viewProjection * (model * vec4(start, 1.0));
                vec4 b = viewProjection * (model * vec4(end, 1.0));
                color = mix(vertexColor, tint.rgb, tint.a);
                if (a.w < nearPlane && b.w < nearPlane) {
                    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
                    return;
                }
                if (a.w < nearPlane) a = mix(a, b, (nearPlane - a.w) / (b.w - a.w));
                if (b.w < nearPlane) b = mix(b, a, (nearPlane - b.w) / (a.w - b.w));
                int corner = gl_VertexID % 6;
                bool atEnd = corner == 1 || corner == 4 || corner == 5;
                float side = corner == 0 || corner == 1 || corner == 4 ? 1.0 : -1.0;
                vec2 along = (b.xy / b.w - a.xy / a.w) * viewport;
                float size = length(along);
                along = size > 1e-4 ? along / size : vec2(1.0, 0.0);
                vec4 p = atEnd ? b : a;
                p.xy += vec2(-along.y, along.x) * side * lineWidth / viewport * p.w;
                // Depth is x + y / w: the same point a little nearer, up to 16 units.
                if (depthTerms.y != 0.0) p.z = (depthTerms.x + depthTerms.y / (p.w - min(16.0, p.w * 0.02))) * p.w;
                gl_Position = p;
            }
            """;

    static final String LINE_FRAGMENT = COMMON + """
            in vec3 color;

            void main() {
                outColor = display(color);
            }
            """;

    /** Fills the picture: the sky's two colours, top to bottom, or its texture. */
    static final String SKY_VERTEX = """
            #version 330 core
            uniform vec3 forward, across, downward;
            out float down;
            out vec3 ray;

            void main() {
                vec2 p = vec2(gl_VertexID == 1 ? 3.0 : -1.0, gl_VertexID == 2 ? 3.0 : -1.0);
                down = p.y * 0.5 + 0.5;
                ray = forward + p.x * across + p.y * downward;
                gl_Position = vec4(p, 1.0, 1.0);
            }
            """;

    static final String SKY_FRAGMENT = COMMON + """
            in float down;
            in vec3 ray;
            uniform vec3 top, bottom;
            uniform int picture;
            uniform bool stars;

            float chance(vec3 p) {
                p = fract(p * vec3(0.1031, 0.1030, 0.0973));
                p += dot(p, p.yxz + 33.33);
                return fract((p.x + p.y) * p.z);
            }

            // A picture lies flat overhead, once every 16 cells 256 height steps up, and gives way to the
            // horizon's colour far out.
            void main() {
                vec3 c = mix(top, bottom, down);
                if (picture >= 0) {
                    vec3 r = normalize(ray);
                    vec2 uv = r.xy / max(r.z, 0.02) * 0.75;
                    vec3 clouds = repeated(picture, uv).rgb;
                    c = mix(bottom, clouds, smoothstep(0.02, 0.2, r.z));
                }
                if (stars) {
                    vec3 at = normalize(ray) * 90.0;
                    float bright = chance(floor(at));
                    float near = length(fract(at) - 0.5);
                    if (bright > 0.985) c += (bright - 0.985) / 0.015 * (1.0 - smoothstep(0.04, 0.12, near));
                }
                outColor = display(c);
            }
            """;

    /** The water as Traxx draws it: a grid of lines at the water level. */
    static final String WATER_VERTEX = """
            #version 330 core
            uniform mat4 viewProjection;
            uniform float extent;
            uniform float waterZ;
            out vec3 world;

            void main() {
                vec2 p = vec2(gl_VertexID == 1 || gl_VertexID == 2 || gl_VertexID == 4, gl_VertexID == 2 || gl_VertexID == 4 || gl_VertexID == 5);
                world = vec3(p * extent, waterZ);
                gl_Position = viewProjection * vec4(world, 1.0);
            }
            """;

    static final String WATER_FRAGMENT = COMMON + """
            in vec3 world;
            uniform vec3 eye;
            uniform float gridWidth;
            uniform float reach;
            uniform bool roundReach;

            void main() {
                vec2 away = abs(world.xy - eye.xy);
                if ((roundReach ? length(away) : max(away.x, away.y)) > reach) discard;
                vec2 g = world.xy / 64.0;
                vec2 lineAt = abs(fract(g - 0.5) - 0.5) / max(fwidth(g), vec2(1e-6));
                float line = 1.0 - smoothstep(gridWidth * 0.5 - 0.5, gridWidth * 0.5 + 0.5, min(lineAt.x, lineAt.y));
                if (line < 0.02) discard;
                outColor = vec4(display(vec3(0.0, 0.8, 1.0)).rgb, line);
            }
            """;
}
