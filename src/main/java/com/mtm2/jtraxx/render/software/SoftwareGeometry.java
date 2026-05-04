package com.mtm2.jtraxx.render.software;

import com.mtm2.jtraxx.render.api.ViewportDefinition;

record Projection(
        int minWorldX,
        int maxWorldX,
        int minWorldY,
        int maxWorldY,
        int width,
        int height) {

    static Projection fromViewport(ViewportDefinition viewport, int width, int height) {
        int halfWidth = viewport.visibleWorldWidth() / 2;
        int halfHeight = viewport.visibleWorldHeight() / 2;
        return new Projection(
                viewport.centerWorldX() - halfWidth,
                viewport.centerWorldX() + halfWidth,
                viewport.centerWorldY() - halfHeight,
                viewport.centerWorldY() + halfHeight,
                width,
                height);
    }

    int pixelToWorldX(int pixelX) {
        return minWorldX + Math.round((pixelX / (float) Math.max(1, width - 1)) * (maxWorldX - minWorldX));
    }

    int pixelToWorldY(int pixelY) {
        return maxWorldY - Math.round((pixelY / (float) Math.max(1, height - 1)) * (maxWorldY - minWorldY));
    }

    int worldToPixelX(int worldX) {
        return Math.round(((worldX - minWorldX) / (float) Math.max(1, maxWorldX - minWorldX)) * (width - 1));
    }

    int worldToPixelY(int worldY) {
        return Math.round(((maxWorldY - worldY) / (float) Math.max(1, maxWorldY - minWorldY)) * (height - 1));
    }
}

record PerspectiveCamera(
        Vec3 position,
        Vec3 right,
        Vec3 up,
        Vec3 forward,
        float focalLength,
        int width,
        int height,
        int farClipWorld) {
    static final float NEAR_CLIP = 32.0f;

    static PerspectiveCamera fromViewport(ViewportDefinition viewport, int width, int height) {
        float yaw = (float) Math.toRadians(viewport.yawDegrees());
        float pitch = (float) Math.toRadians(viewport.pitchDegrees());
        Vec3 forward = new Vec3(
                (float) (Math.sin(yaw) * Math.cos(pitch)),
                (float) (Math.cos(yaw) * Math.cos(pitch)),
                (float) Math.sin(pitch));
        Vec3 right = new Vec3((float) Math.cos(yaw), (float) -Math.sin(yaw), 0.0f).normalize();
        Vec3 up = right.cross(forward).normalize();
        float focalLength = (width / 2.0f) / (float) Math.tan(Math.toRadians(viewport.fovDegrees() / 2.0f));
        return new PerspectiveCamera(
                new Vec3(viewport.cameraWorldX(), viewport.cameraWorldY(), viewport.cameraWorldZ()),
                right,
                up,
                forward.normalize(),
                focalLength,
                width,
                height,
                viewport.farClipWorld());
    }

    CameraSpacePoint toCameraSpace(Vec3 worldPoint) {
        Vec3 delta = worldPoint.subtract(position);
        return new CameraSpacePoint(
                worldPoint,
                delta.dot(right),
                delta.dot(up),
                delta.dot(forward));
    }

    ProjectedVertex project(Vec3 worldPoint) {
        CameraSpacePoint point = toCameraSpace(worldPoint);
        float cameraX = point.cameraX();
        float cameraY = point.cameraY();
        float cameraZ = point.cameraZ();
        if (cameraZ <= NEAR_CLIP || cameraZ > farClipWorld) {
            return null;
        }
        float screenX = (width / 2.0f) + (cameraX * focalLength / cameraZ);
        float screenY = (height / 2.0f) - (cameraY * focalLength / cameraZ);
        return new ProjectedVertex(screenX, screenY, cameraZ);
    }
}

record CameraSpacePoint(Vec3 worldPoint, float cameraX, float cameraY, float cameraZ) {
}

record ClippedLine(Vec3 worldA, Vec3 worldB) {
}

record Vec3(float x, float y, float z) {
    Vec3 add(Vec3 other) {
        return new Vec3(x + other.x, y + other.y, z + other.z);
    }

    Vec3 subtract(Vec3 other) {
        return new Vec3(x - other.x, y - other.y, z - other.z);
    }

    float dot(Vec3 other) {
        return x * other.x + y * other.y + z * other.z;
    }

    Vec3 cross(Vec3 other) {
        return new Vec3(
                y * other.z - z * other.y,
                z * other.x - x * other.z,
                x * other.y - y * other.x);
    }

    Vec3 normalize() {
        float length = (float) Math.sqrt(dot(this));
        if (length < 0.0001f) {
            return new Vec3(0.0f, 0.0f, 0.0f);
        }
        return new Vec3(x / length, y / length, z / length);
    }
}

record ModelAnchor(float offsetX, float offsetY, float offsetZ) {
}
