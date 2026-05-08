import {
  disposeSession,
  loadPodFromFile,
  loadPodFromUrl
} from "./api.js";
import { ViewerScene } from "./viewer-scene.js";

export class TruckViewerApp {
  constructor(documentRef) {
    this.document = documentRef;
    this.scene = null;
    this.currentSession = null;
    this.loading = false;
  }

  mount() {
    this.cacheDom();
    this.scene = new ViewerScene(this.viewport);
    this.fileInput.addEventListener("change", () => this.handleLocalFile());
    this.openFileButton.addEventListener("click", () => this.fileInput.click());
    this.openUrlButton.addEventListener("click", () => this.handleUrlOpen());
    this.toggleSidebarButton.addEventListener("click", () => this.toggleSidebar());
    this.clearTempButton.addEventListener("click", () => this.clearSession());
    this.resetCameraButton.addEventListener("click", () => this.scene.resetCamera());
    this.toggleTextures.addEventListener("change", () => this.scene.setTexturesEnabled(this.toggleTextures.checked));
    this.toggleWireframe.addEventListener("change", () => this.scene.setWireframeEnabled(this.toggleWireframe.checked));
    this.toggleAxes.addEventListener("change", () => this.scene.setAxesVisible(this.toggleAxes.checked));
    this.toggleScrape.addEventListener("change", () => this.scene.setScrapePointsVisible(this.toggleScrape.checked));
    this.toggleBounds.addEventListener("change", () => this.scene.setBoundsVisible(this.toggleBounds.checked));
    this.renderIdleState();
  }

  cacheDom() {
    const $ = (id) => this.document.getElementById(id);
    this.fileInput = $("file-input");
    this.openFileButton = $("open-file-button");
    this.urlInput = $("url-input");
    this.openUrlButton = $("open-url-button");
    this.toggleSidebarButton = $("toggle-sidebar-button");
    this.clearTempButton = $("clear-temp-button");
    this.resetCameraButton = $("reset-camera-button");
    this.toggleTextures = $("toggle-textures");
    this.toggleWireframe = $("toggle-wireframe");
    this.toggleAxes = $("toggle-axes");
    this.toggleScrape = $("toggle-scrape");
    this.toggleBounds = $("toggle-bounds");
    this.statusText = $("status-text");
    this.viewport = $("viewport");
    this.mainLayout = $("main-layout");
    this.manifestSummary = $("manifest-summary");
    this.warnings = $("warnings");
  }

  toggleSidebar() {
    const collapsed = this.mainLayout.classList.toggle("sidebar-collapsed");
    this.toggleSidebarButton.textContent = collapsed ? "Show details" : "Hide details";
    requestAnimationFrame(() => this.scene.resize());
  }

  async handleLocalFile() {
    const file = this.fileInput.files?.[0];
    if (!file) {
      return;
    }
    await this.withLoading(`Copying ${file.name} into OPFS...`, async () => {
      this.currentSession = await loadPodFromFile(file);
      this.renderSession();
      this.setStatus(`Loaded ${file.name}.`);
    });
    this.fileInput.value = "";
  }

  async handleUrlOpen() {
    const url = this.urlInput.value.trim();
    if (!url) {
      this.setStatus("Enter a POD URL first.");
      return;
    }
    await this.withLoading(`Fetching ${url}...`, async () => {
      this.currentSession = await loadPodFromUrl(url);
      this.renderSession();
      this.setStatus(`Loaded POD from ${url}.`);
    });
  }

  async clearSession() {
    if (this.currentSession?.sessionId) {
      await disposeSession(this.currentSession.sessionId);
    }
    this.currentSession = null;
    this.scene.clear();
    this.renderIdleState();
    this.setStatus("Session temp files cleared.");
  }

  renderIdleState() {
    this.manifestSummary.innerHTML = "";
    this.warnings.innerHTML = '<div class="empty-state">No warnings.</div>';
  }

  renderSession() {
    const session = this.currentSession;
    if (!session) {
      this.renderIdleState();
      return;
    }

    this.scene.setAssembly(session.assembly);
    this.scene.setTexturesEnabled(this.toggleTextures.checked);
    this.scene.setWireframeEnabled(this.toggleWireframe.checked);
    this.scene.setAxesVisible(this.toggleAxes.checked);
    this.scene.setScrapePointsVisible(this.toggleScrape.checked);
    this.scene.setBoundsVisible(this.toggleBounds.checked);

    this.manifestSummary.innerHTML = renderKeyValues([
      ["truckName", session.manifest.truckName || "<missing>"],
      ["truckModelBaseName", session.manifest.truckModelBaseName || "<missing>"],
      ["tireModelBaseName", session.manifest.tireModelBaseName || "<missing>"],
      ["axleModelName", session.manifest.axleModelName || "<missing>"],
      ["shockTextureName", session.manifest.shockTextureName || "<none>"],
      ["barTextureName", session.manifest.barTextureName || "<none>"],
      ["Instrument Cluster", session.manifest.instrumentCluster || "<none>"],
      ["Wave files", session.manifest.waveFiles.join(", ") || "<none>"],
      ["Lights", String(session.manifest.numberOfLights ?? 0)],
      ["Source", session.sourceMode === "disk" ? "disk" : "URL"],
      ["Entries", String(session.podIndex.entries.length)],
      ["Wheel anchors", String(Object.keys(session.manifest.wheelAnchors).length)],
      ["Scrape points", String(session.manifest.scrapePoints.length)]
    ]);

    const warnings = session.assembly.warnings ?? [];
    this.warnings.innerHTML = warnings.length
      ? renderList(warnings.map((warning) => ({ title: warning, detail: "", kind: "warning" })))
      : '<div class="empty-state">No warnings.</div>';
  }

  async withLoading(message, work) {
    if (this.loading) {
      return;
    }
    this.loading = true;
    this.setControlsEnabled(false);
    this.setStatus(message);
    try {
      await work();
    } catch (error) {
      this.setStatus(error.message);
      this.warnings.innerHTML = renderList([{ title: error.message, detail: "", kind: "warning" }]);
    } finally {
      this.loading = false;
      this.setControlsEnabled(true);
    }
  }

  setControlsEnabled(enabled) {
    for (const control of [
      this.openFileButton,
      this.openUrlButton,
      this.toggleSidebarButton,
      this.clearTempButton,
      this.resetCameraButton,
      this.urlInput
    ]) {
      control.disabled = !enabled;
    }
  }

  setStatus(message) {
    this.statusText.textContent = message;
  }
}

function renderKeyValues(entries) {
  return entries
    .map(([key, value]) => `<dt>${escapeHtml(key)}</dt><dd>${escapeHtml(value)}</dd>`)
    .join("");
}

function renderList(items) {
  if (!items.length) {
    return '<div class="empty-state">Nothing to show.</div>';
  }
  return items
    .map((item) => {
      const klass = item.kind === "warning" ? "list-item warning-item" : "list-item";
      return `<div class="${klass}"><strong>${escapeHtml(item.title)}</strong>${item.detail ? `<span>${escapeHtml(item.detail)}</span>` : ""}</div>`;
    })
    .join("");
}

function escapeHtml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}
