import express from 'express';
import fs from 'fs';
import path from 'path';
import { fileURLToPath } from 'url';
import JSZip from 'jszip';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ANDROID_PROJECT_DIR = path.resolve(__dirname, 'android-optimust');

interface ProjectFileEntry {
  path: string;
  sizeBytes: number;
  category: string;
}

function categorizeFile(relPath: string): string {
  if (relPath.startsWith('.github/') || relPath === 'version.properties') return 'CI/CD & Versioning';
  if (relPath.endsWith('.gradle.kts') || relPath.endsWith('.toml') || relPath.endsWith('.properties')) {
    return 'Gradle & Dependencies';
  }
  if (relPath.includes('/shizuku/') || relPath.endsWith('.aidl')) return 'Shizuku & AIDL';
  if (relPath.includes('/data/')) return 'Room & DataStore';
  if (relPath.includes('/system/')) return 'System & Storage Engines';
  if (relPath.includes('/ui/')) return 'Jetpack Compose UI';
  if (relPath.includes('/test/')) return 'Unit Tests';
  if (relPath.endsWith('.xml')) return 'Manifest & Resources';
  return 'Root & Docs';
}

function collectFiles(dir: string, baseDir: string, acc: ProjectFileEntry[] = []): ProjectFileEntry[] {
  if (!fs.existsSync(dir)) return acc;
  const entries = fs.readdirSync(dir, { withFileTypes: true });
  for (const entry of entries) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      collectFiles(full, baseDir, acc);
    } else if (entry.isFile()) {
      const rel = path.relative(baseDir, full).replace(/\\/g, '/');
      const stat = fs.statSync(full);
      acc.push({
        path: rel,
        sizeBytes: stat.size,
        category: categorizeFile(rel),
      });
    }
  }
  return acc.sort((a, b) => a.path.localeCompare(b.path));
}

async function startServer() {
  const app = express();
  const PORT = 3000;

  app.get('/api/project-files', (_req, res) => {
    try {
      const files = collectFiles(ANDROID_PROJECT_DIR, ANDROID_PROJECT_DIR);
      const versionPropsPath = path.join(ANDROID_PROJECT_DIR, 'version.properties');
      const versionProps = fs.existsSync(versionPropsPath)
        ? fs.readFileSync(versionPropsPath, 'utf-8')
        : '';
      res.json({
        projectName: 'Optimust',
        version: '1.0.0',
        developer: 'harissabtulibur',
        totalFiles: files.length,
        versionProperties: versionProps,
        files,
      });
    } catch (err) {
      res.status(500).json({ error: 'Gagal membaca daftar file proyek Android.' });
    }
  });

  app.get('/api/project-file', (req, res) => {
    const requested = String(req.query.path || '');
    if (!requested || requested.includes('..')) {
      res.status(400).json({ error: 'Path file tidak valid.' });
      return;
    }
    const resolved = path.resolve(ANDROID_PROJECT_DIR, requested);
    if (!resolved.startsWith(ANDROID_PROJECT_DIR + path.sep) || !fs.existsSync(resolved)) {
      res.status(404).json({ error: 'File tidak ditemukan.' });
      return;
    }
    try {
      const content = fs.readFileSync(resolved, 'utf-8');
      res.json({ path: requested, content });
    } catch {
      res.status(500).json({ error: 'Gagal membaca isi file.' });
    }
  });

  app.get('/api/download-project', async (_req, res) => {
    try {
      const zip = new JSZip();
      const files = collectFiles(ANDROID_PROJECT_DIR, ANDROID_PROJECT_DIR);
      for (const file of files) {
        const full = path.join(ANDROID_PROJECT_DIR, file.path);
        const buf = fs.readFileSync(full);
        zip.file(file.path, buf);
      }
      const archive = await zip.generateAsync({
        type: 'nodebuffer',
        compression: 'DEFLATE',
        compressionOptions: { level: 6 },
      });
      res.setHeader('Content-Type', 'application/zip');
      res.setHeader('Content-Disposition', 'attachment; filename="optimust-android-project.zip"');
      res.send(archive);
    } catch {
      res.status(500).json({ error: 'Gagal mengemas arsip proyek Android.' });
    }
  });

  if (process.env.NODE_ENV !== 'production') {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distPath = path.resolve(__dirname, 'dist');
    app.use(express.static(distPath));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distPath, 'index.html'));
    });
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`Optimust Studio server running at http://0.0.0.0:${PORT}`);
  });
}

startServer();
