package com.example.engine

import android.opengl.GLES20

class WorldShaderProgram {
    val programId: Int
    val aPosition: Int
    val aNormal: Int
    val uMvpMatrix: Int
    val uModelMatrix: Int
    val uColor: Int
    val uSunDir: Int
    val uSunColor: Int
    val uCameraPos: Int
    val uFogColor: Int
    val uSpecularStrength: Int
    val uEmissive: Int

    init {
        val vs = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = normalize(mat3(uModelMatrix) * aNormal);
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """.trimIndent()

        val fs = """
            precision mediump float;
            uniform vec3 uColor;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uCameraPos;
            uniform vec3 uFogColor;
            uniform float uSpecularStrength;
            uniform float uEmissive;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            void main() {
                vec3 N = normalize(vNormal);
                vec3 L = normalize(uSunDir);
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 H = normalize(L + V);

                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(vec3(0.22, 0.24, 0.30), uFogColor * 0.65 + vec3(0.20), hemi);
                float diff = max(dot(N, L), 0.0);
                float spec = pow(max(dot(N, H), 0.0), 32.0) * uSpecularStrength;

                vec3 lit = uColor * (ambient * 0.72 + uSunColor * diff * 0.85) + uSunColor * spec + uColor * uEmissive;

                float dist = length(uCameraPos - vWorldPos);
                float fog = clamp((dist - 120.0) / 290.0, 0.0, 0.92);
                vec3 finalColor = mix(lit, uFogColor, fog);
                gl_FragColor = vec4(finalColor, 1.0);
            }
        """.trimIndent()

        programId = linkProgram(vs, fs)
        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        uMvpMatrix = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uColor = GLES20.glGetUniformLocation(programId, "uColor")
        uSunDir = GLES20.glGetUniformLocation(programId, "uSunDir")
        uSunColor = GLES20.glGetUniformLocation(programId, "uSunColor")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uSpecularStrength = GLES20.glGetUniformLocation(programId, "uSpecularStrength")
        uEmissive = GLES20.glGetUniformLocation(programId, "uEmissive")
    }
}

class TerrainShaderProgram {
    val programId: Int
    val aPosition: Int
    val aNormal: Int
    val uMvpMatrix: Int
    val uSunDir: Int
    val uSunColor: Int
    val uCameraPos: Int
    val uFogColor: Int

    init {
        val vs = """
            uniform mat4 uMvpMatrix;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            void main() {
                vWorldPos = aPosition;
                vNormal = normalize(aNormal);
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """.trimIndent()

        val fs = """
            precision mediump float;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uCameraPos;
            uniform vec3 uFogColor;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            void main() {
                vec3 grass = vec3(0.20, 0.48, 0.24);
                vec3 urban = vec3(0.24, 0.26, 0.30);
                vec3 sand = vec3(0.86, 0.74, 0.52);
                vec3 deepFloor = vec3(0.08, 0.22, 0.30);

                vec3 baseColor = urban;
                if (vWorldPos.x < -120.0 && vWorldPos.z < -100.0) {
                    baseColor = mix(grass, vec3(0.30, 0.52, 0.26), clamp(vWorldPos.y * 0.1, 0.0, 1.0));
                } else if (vWorldPos.x > 113.0) {
                    float t = clamp((vWorldPos.x - 113.0) / 35.0, 0.0, 1.0);
                    baseColor = mix(sand, deepFloor, clamp((-vWorldPos.y - 0.5) * 0.35, 0.0, 1.0));
                } else if (abs(vWorldPos.x) < 120.0 && abs(vWorldPos.z) > 20.0 && mod(floor(vWorldPos.x * 0.04) + floor(vWorldPos.z * 0.04), 2.0) < 0.5) {
                    baseColor = mix(urban, grass, 0.45);
                }

                vec3 N = normalize(vNormal);
                vec3 L = normalize(uSunDir);
                float diff = max(dot(N, L), 0.0);
                vec3 lit = baseColor * (vec3(0.35) + uSunColor * diff * 0.8);

                float dist = length(uCameraPos - vWorldPos);
                float fog = clamp((dist - 120.0) / 290.0, 0.0, 0.92);
                gl_FragColor = vec4(mix(lit, uFogColor, fog), 1.0);
            }
        """.trimIndent()

        programId = linkProgram(vs, fs)
        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        uMvpMatrix = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uSunDir = GLES20.glGetUniformLocation(programId, "uSunDir")
        uSunColor = GLES20.glGetUniformLocation(programId, "uSunColor")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
    }
}

class WaterShaderProgram {
    val programId: Int
    val aPosition: Int
    val aNormal: Int
    val uMvpMatrix: Int
    val uTime: Int
    val uSunDir: Int
    val uSunColor: Int
    val uCameraPos: Int
    val uFogColor: Int
    val uWaterColor: Int

    init {
        val vs = """
            uniform mat4 uMvpMatrix;
            uniform float uTime;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            varying vec3 vWorldPos;
            void main() {
                float wave = sin(aPosition.x * 0.22 + uTime * 2.2) * 0.14 +
                             cos(aPosition.z * 0.18 + uTime * 1.8) * 0.12;
                vec3 pos = vec3(aPosition.x, aPosition.y + wave, aPosition.z);
                vWorldPos = pos;
                gl_Position = uMvpMatrix * vec4(pos, 1.0);
            }
        """.trimIndent()

        val fs = """
            precision mediump float;
            uniform float uTime;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uCameraPos;
            uniform vec3 uFogColor;
            uniform vec3 uWaterColor;
            varying vec3 vWorldPos;
            void main() {
                float nx = cos(vWorldPos.x * 0.35 + uTime * 2.4) * 0.18;
                float nz = sin(vWorldPos.z * 0.30 + uTime * 2.0) * 0.18;
                vec3 N = normalize(vec3(nx, 1.0, nz));
                vec3 L = normalize(uSunDir);
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 H = normalize(L + V);

                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0);
                float spec = pow(max(dot(N, H), 0.0), 64.0) * 1.1;
                vec3 base = mix(uWaterColor, uFogColor, fresnel * 0.55);
                vec3 lit = base + uSunColor * spec;

                float dist = length(uCameraPos - vWorldPos);
                float fog = clamp((dist - 120.0) / 290.0, 0.0, 0.92);
                gl_FragColor = vec4(mix(lit, uFogColor, fog), 0.86);
            }
        """.trimIndent()

        programId = linkProgram(vs, fs)
        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        uMvpMatrix = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uTime = GLES20.glGetUniformLocation(programId, "uTime")
        uSunDir = GLES20.glGetUniformLocation(programId, "uSunDir")
        uSunColor = GLES20.glGetUniformLocation(programId, "uSunColor")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uWaterColor = GLES20.glGetUniformLocation(programId, "uWaterColor")
    }
}

private fun compileShader(type: Int, code: String): Int {
    val shader = GLES20.glCreateShader(type)
    GLES20.glShaderSource(shader, code)
    GLES20.glCompileShader(shader)
    return shader
}

private fun linkProgram(vsCode: String, fsCode: String): Int {
    val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsCode)
    val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsCode)
    val prog = GLES20.glCreateProgram()
    GLES20.glAttachShader(prog, vs)
    GLES20.glAttachShader(prog, fs)
    GLES20.glLinkProgram(prog)
    return prog
}
