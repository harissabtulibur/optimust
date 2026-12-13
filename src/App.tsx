import { useEffect, useMemo, useState } from 'react';
import {
  Check,
  Copy,
  Download,
  FileCode2,
  FolderGit2,
  HardDrive,
  Info,
  MemoryStick,
  Search,
  ShieldCheck,
  Smartphone,
  Tablet,
} from 'lucide-react';

type StudioTab = 'architecture' | 'blueprint' | 'source' | 'cicd';

interface ProjectFileEntry {
  path: string;
  sizeBytes: number;
  category: string;
}

interface ProjectManifest {
  projectName: string;
  version: string;
  developer: string;
  totalFiles: number;
  versionProperties: string;
  files: ProjectFileEntry[];
}

const SIDEBAR_MODULES = [
  { id: 1, name: 'Dashboard', role: 'RAM, CPU, GPU, storage, battery, Shizuku, optimization mode (5–10s active-only polling)' },
  { id: 2, name: 'RAM Monitor', role: 'ActivityManager, /proc/meminfo, zRAM/Swap, memory pressure, Room history' },
  { id: 3, name: 'Memory Map', role: 'System, Foreground, Background, Cached, Buffers, Available (estimates clearly marked)' },
  { id: 4, name: 'App Analyzer', role: 'Paginated app inspector, UsageStats status, bounded icon cache, Active App Limit' },
  { id: 5, name: 'Force Close Manager', role: 'Manual multi-select force-stop via Shizuku with mandatory warning confirmation' },
  { id: 6, name: 'Chrome Manager', role: 'Chrome process memory via Shizuku, threshold alerts, zero cache/history deletion' },
  { id: 7, name: 'Smart Protection', role: 'Auto-protects Launcher, System UI, Keyboard, Accessibility, Foreground + manual list' },
  { id: 8, name: 'System Information', role: 'Device, CPU, GPU/OpenGL/Vulkan, RAM, Android/One UI, Thermal, Display, TXT/PDF export' },
  { id: 9, name: 'Storage Center', role: 'Internal, SD Card, USB, External SSD via StorageManager & StatFs + Diagnostics' },
  { id: 10, name: 'SD Card Checker', role: 'Option A read-only metadata check + Option B SAF SHA-256 read-write test' },
  { id: 11, name: 'Storage Benchmark', role: 'Separate sequential & 4K random benchmark using small buffers and temp files' },
  { id: 12, name: 'Storage Cleaner', role: 'SAF folder scan for large, duplicate, and identifiable temp files with manual confirmation' },
  { id: 13, name: 'History', role: 'Room Database logs for RAM, Chrome, Force-Stop, Modes, SD Checker, Benchmark, Errors' },
  { id: 14, name: 'Notification Center', role: 'Configurable local alerts for RAM, limits, Chrome, storage, SD card, Shizuku, thermal' },
  { id: 15, name: 'Settings', role: '14 preference groups stored in DataStore with Room retention pruning' },
  { id: 16, name: 'About Optimust', role: 'Version 1.0.0 metadata, developer harissabtulibur, device & Shizuku status' },
];

const VERIFIED_STACK = [
  { component: 'Android Gradle Plugin', artifact: 'com.android.application', version: '8.7.3' },
  { component: 'Kotlin & Compose Compiler', artifact: 'org.jetbrains.kotlin.plugin.compose', version: '2.1.10' },
  { component: 'Jetpack Compose BOM', artifact: 'androidx.compose:compose-bom', version: '2025.02.00' },
  { component: 'Room Database (KSP)', artifact: 'androidx.room:room-runtime / room-ktx', version: '2.6.1' },
  { component: 'Shizuku Official API', artifact: 'dev.rikka.shizuku:api & provider', version: '13.1.5' },
  { component: 'Hidden API Bypass', artifact: 'org.lsposed.hiddenapibypass:hiddenapibypass', version: '6.2' },
  { component: 'SAF DocumentFile', artifact: 'androidx.documentfile:documentfile', version: '1.0.1' },
];

export default function App() {
  const [activeTab, setActiveTab] = useState<StudioTab>('architecture');
  const [manifest, setManifest] = useState<ProjectManifest | null>(null);
  const [manifestError, setManifestError] = useState<string | null>(null);

  // Source Explorer state
  const [selectedCategory, setSelectedCategory] = useState<string>('All');
  const [fileSearch, setFileSearch] = useState('');
  const [selectedFilePath, setSelectedFilePath] = useState<string>('README.md');
  const [fileContent, setFileContent] = useState<string>('');
  const [loadingFile, setLoadingFile] = useState(false);
  const [copiedPath, setCopiedPath] = useState(false);

  // Blueprint Interactive State
  const [blueprintModuleId, setBlueprintModuleId] = useState<number>(10);
  const [blueprintDevice, setBlueprintDevice] = useState<'tablet' | 'phone'>('tablet');
  const [shizukuConnected, setShizukuConnected] = useState(true);
  const [sdMounted, setSdMounted] = useState(true);
  const [showSdModal, setShowSdModal] = useState(false);
  const [sdConsentChecked, setSdConsentChecked] = useState(false);
  const [sdBlueprintResult, setSdBlueprintResult] = useState<string | null>(null);
  const [simVersionPatch, setSimVersionPatch] = useState(0);

  useEffect(() => {
    fetch('/api/project-files')
      .then((res) => {
        if (!res.ok) throw new Error('Gagal memuat daftar file proyek.');
        return res.json();
      })
      .then((data: ProjectManifest) => {
        setManifest(data);
        if (data.files.length > 0 && !data.files.some((f) => f.path === selectedFilePath)) {
          setSelectedFilePath(data.files[0].path);
        }
      })
      .catch((err) => setManifestError(err.message));
  }, []);

  useEffect(() => {
    if (!selectedFilePath) return;
    setLoadingFile(true);
    fetch(`/api/project-file?path=${encodeURIComponent(selectedFilePath)}`)
      .then((res) => res.json())
      .then((data) => {
        setFileContent(data.content ?? '');
      })
      .catch(() => setFileContent('Gagal memuat isi file.'))
      .finally(() => setLoadingFile(false));
  }, [selectedFilePath]);

  const categories = useMemo(() => {
    if (!manifest) return ['All'];
    return ['All', ...Array.from(new Set(manifest.files.map((f) => f.category)))];
  }, [manifest]);

  const filteredFiles = useMemo(() => {
    if (!manifest) return [];
    return manifest.files.filter((f) => {
      const catOk = selectedCategory === 'All' || f.category === selectedCategory;
      const queryOk = !fileSearch || f.path.toLowerCase().includes(fileSearch.toLowerCase());
      return catOk && queryOk;
    });
  }, [manifest, selectedCategory, fileSearch]);

  const handleCopyCode = () => {
    if (!fileContent) return;
    navigator.clipboard.writeText(fileContent).then(() => {
      setCopiedPath(true);
      setTimeout(() => setCopiedPath(false), 1800);
    });
  };

  const openFileInExplorer = (path: string) => {
    setSelectedCategory('All');
    setSelectedFilePath(path);
    setActiveTab('source');
  };

  const activeBlueprintModule =
    SIDEBAR_MODULES.find((m) => m.id === blueprintModuleId) ?? SIDEBAR_MODULES[0];

  return (
    <div className="min-h-screen bg-[#0D1117] text-[#E6EDF3] flex flex-col">
      {/* Top Bar Contract: 3 zones separated by gap-8 */}
      <header className="sticky top-0 z-30 border-b border-[#30363D] bg-[#0D1117]/95 backdrop-blur-sm">
        <div className="max-w-[1440px] mx-auto px-6 h-16 flex items-center justify-between gap-8">
          <a
            href="#top"
            onClick={(e) => {
              e.preventDefault();
              setActiveTab('architecture');
            }}
            className="text-lg font-bold tracking-tight text-[#E6EDF3] whitespace-nowrap shrink-0"
          >
            Optimust Studio
          </a>

          <nav className="hidden md:flex items-center gap-6 text-sm font-medium">
            <button
              type="button"
              onClick={() => setActiveTab('architecture')}
              className={`whitespace-nowrap shrink-0 transition-colors py-1 border-b-2 ${
                activeTab === 'architecture'
                  ? 'text-[#38BDF8] border-[#38BDF8]'
                  : 'text-[#9BA7B4] border-transparent hover:text-[#E6EDF3]'
              }`}
            >
              Architecture
            </button>
            <button
              type="button"
              onClick={() => setActiveTab('blueprint')}
              className={`whitespace-nowrap shrink-0 transition-colors py-1 border-b-2 ${
                activeTab === 'blueprint'
                  ? 'text-[#38BDF8] border-[#38BDF8]'
                  : 'text-[#9BA7B4] border-transparent hover:text-[#E6EDF3]'
              }`}
            >
              UI Blueprint
            </button>
            <button
              type="button"
              onClick={() => setActiveTab('source')}
              className={`whitespace-nowrap shrink-0 transition-colors py-1 border-b-2 ${
                activeTab === 'source'
                  ? 'text-[#38BDF8] border-[#38BDF8]'
                  : 'text-[#9BA7B4] border-transparent hover:text-[#E6EDF3]'
              }`}
            >
              Source Explorer
            </button>
            <button
              type="button"
              onClick={() => setActiveTab('cicd')}
              className={`whitespace-nowrap shrink-0 transition-colors py-1 border-b-2 ${
                activeTab === 'cicd'
                  ? 'text-[#38BDF8] border-[#38BDF8]'
                  : 'text-[#9BA7B4] border-transparent hover:text-[#E6EDF3]'
              }`}
            >
              GitHub CI/CD
            </button>
          </nav>

          <div className="shrink-0">
            <a
              href="/api/download-project"
              download="optimust-android-project.zip"
              className="inline-flex items-center gap-2 px-4 py-2 text-xs font-semibold rounded-lg bg-[#38BDF8] text-[#062130] hover:bg-[#7DD3FC] transition-colors whitespace-nowrap shrink-0"
            >
              <Download className="w-4 h-4" />
              <span>Download Android ZIP</span>
            </a>
          </div>
        </div>

        {/* Mobile navigation strip */}
        <div className="flex md:hidden items-center gap-2 px-4 pb-3 overflow-x-auto">
          {(
            [
              ['architecture', 'Architecture'],
              ['blueprint', 'UI Blueprint'],
              ['source', 'Source Explorer'],
              ['cicd', 'GitHub CI/CD'],
            ] as const
          ).map(([id, label]) => (
            <button
              key={id}
              type="button"
              onClick={() => setActiveTab(id)}
              className={`px-3 py-1.5 text-xs font-medium rounded-md whitespace-nowrap shrink-0 ${
                activeTab === id
                  ? 'bg-[#1F2630] text-[#38BDF8] border border-[#30363D]'
                  : 'text-[#9BA7B4] hover:text-[#E6EDF3]'
              }`}
            >
              {label}
            </button>
          ))}
        </div>
      </header>

      <main className="flex-1 max-w-[1440px] w-full mx-auto px-6 py-8">
        {activeTab === 'architecture' && (
          <div className="space-y-8">
            <section className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-stretch">
              <div className="lg:col-span-8 bg-[#161B22] border border-[#30363D] rounded-xl p-6 flex flex-col justify-between">
                <div>
                  <p className="text-xs text-[#9BA7B4] mb-2">
                    Android Kotlin · Jetpack Compose · Material 3 · Room · Shizuku 13.1.5
                  </p>
                  <h1 className="text-2xl sm:text-3xl font-bold text-[#E6EDF3] tracking-tight text-balance">
                    Optimust — Android RAM & System Optimization Center
                  </h1>
                  <p className="mt-3 text-sm sm:text-base text-[#9BA7B4] leading-relaxed max-w-3xl">
                    Proyek Android siap-build untuk Samsung Galaxy Tab A9 (RAM 4 GB, Android 9+, tanpa root).
                    Dibangun tanpa izin <span className="font-mono text-[#E6EDF3]">INTERNET</span> untuk privasi total,
                    dilengkapi workflow GitHub Actions yang menghasilkan{' '}
                    <span className="font-mono text-[#38BDF8]">optimust.apk</span> dengan auto-increment versi{' '}
                    <span className="font-mono text-[#34D399]">1.0.0 → 1.0.1</span> dan keystore persisten agar update
                    tidak perlu install ulang dari awal.
                  </p>
                </div>

                <div className="mt-6 pt-5 border-t border-[#30363D] flex flex-wrap items-center gap-3">
                  <a
                    href="/api/download-project"
                    download="optimust-android-project.zip"
                    className="inline-flex items-center gap-2 px-4 py-2 text-sm font-semibold rounded-lg bg-[#38BDF8] text-[#062130] hover:bg-[#7DD3FC] transition-colors whitespace-nowrap"
                  >
                    <Download className="w-4 h-4" />
                    <span>Unduh Source Code Android (.zip)</span>
                  </a>
                  <button
                    type="button"
                    onClick={() => setActiveTab('source')}
                    className="inline-flex items-center gap-2 px-4 py-2 text-sm font-medium rounded-lg border border-[#30363D] bg-[#0D1117] text-[#E6EDF3] hover:border-[#38BDF8] transition-colors whitespace-nowrap"
                  >
                    <FileCode2 className="w-4 h-4" />
                    <span>Telusuri {manifest?.totalFiles ?? 30} File Kotlin & Gradle</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => setActiveTab('cicd')}
                    className="inline-flex items-center gap-2 px-4 py-2 text-sm font-medium rounded-lg border border-[#30363D] bg-[#0D1117] text-[#E6EDF3] hover:border-[#34D399] transition-colors whitespace-nowrap"
                  >
                    <FolderGit2 className="w-4 h-4" />
                    <span>Lihat Konfigurasi Update APK</span>
                  </button>
                </div>
              </div>

              <div className="lg:col-span-4 bg-[#161B22] border border-[#30363D] rounded-xl p-6 flex flex-col justify-between">
                <h2 className="text-base font-semibold text-[#E6EDF3] mb-4">Spesifikasi Proyek</h2>
                <dl className="space-y-3 text-sm">
                  <div className="flex justify-between gap-4 border-b border-[#30363D]/60 pb-2">
                    <dt className="text-[#9BA7B4]">Aplikasi</dt>
                    <dd className="font-mono text-[#E6EDF3] tabular-nums">Optimust v1.0.0</dd>
                  </div>
                  <div className="flex justify-between gap-4 border-b border-[#30363D]/60 pb-2">
                    <dt className="text-[#9BA7B4]">Developer</dt>
                    <dd className="font-mono text-[#E6EDF3]">harissabtulibur</dd>
                  </div>
                  <div className="flex justify-between gap-4 border-b border-[#30363D]/60 pb-2">
                    <dt className="text-[#9BA7B4]">Target Utama</dt>
                    <dd className="font-mono text-[#E6EDF3]">Galaxy Tab A9 (4 GB)</dd>
                  </div>
                  <div className="flex justify-between gap-4 border-b border-[#30363D]/60 pb-2">
                    <dt className="text-[#9BA7B4]">SDK Range</dt>
                    <dd className="font-mono text-[#E6EDF3] tabular-nums">API 28 (Android 9) – 35</dd>
                  </div>
                  <div className="flex justify-between gap-4 border-b border-[#30363D]/60 pb-2">
                    <dt className="text-[#9BA7B4]">Output APK</dt>
                    <dd className="font-mono text-[#38BDF8]">optimust.apk</dd>
                  </div>
                  <div className="flex justify-between gap-4">
                    <dt className="text-[#9BA7B4]">Jaringan / Privasi</dt>
                    <dd className="font-mono text-[#34D399]">100% Offline (No INTERNET)</dd>
                  </div>
                </dl>
              </div>
            </section>

            {/* 4-column summary strip */}
            <section className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
              <div className="bg-[#161B22] border border-[#30363D] rounded-xl p-4">
                <div className="flex items-center justify-between text-[#9BA7B4] text-xs mb-2">
                  <span>Optimasi RAM 4 GB</span>
                  <MemoryStick className="w-4 h-4 text-[#38BDF8]" />
                </div>
                <p className="text-lg font-semibold text-[#E6EDF3] tabular-nums">5–10 detik aktif</p>
                <p className="text-xs text-[#9BA7B4] mt-1">
                  Polling otomatis berhenti saat dashboard ditutup atau di-pause. Cache ikon dibatasi 48 item.
                </p>
              </div>

              <div className="bg-[#161B22] border border-[#30363D] rounded-xl p-4">
                <div className="flex items-center justify-between text-[#9BA7B4] text-xs mb-2">
                  <span>Shizuku Non-Root</span>
                  <ShieldCheck className="w-4 h-4 text-[#34D399]" />
                </div>
                <p className="text-lg font-semibold text-[#E6EDF3] tabular-nums">API v13.1.5 + AIDL</p>
                <p className="text-xs text-[#9BA7B4] mt-1">
                  UserService + HiddenApiBypass 6.2 dengan fallback aman saat Shizuku belum aktif.
                </p>
              </div>

              <div className="bg-[#161B22] border border-[#30363D] rounded-xl p-4">
                <div className="flex items-center justify-between text-[#9BA7B4] text-xs mb-2">
                  <span>SD Card Checker</span>
                  <HardDrive className="w-4 h-4 text-[#FBBF24]" />
                </div>
                <p className="text-lg font-semibold text-[#E6EDF3]">Opsi A & Opsi B</p>
                <p className="text-xs text-[#9BA7B4] mt-1">
                  Metadata check baca-saja serta uji tulis-baca SHA-256 via SAF dengan peringatan wajib.
                </p>
              </div>

              <div className="bg-[#161B22] border border-[#30363D] rounded-xl p-4">
                <div className="flex items-center justify-between text-[#9BA7B4] text-xs mb-2">
                  <span>Update Tanpa Uninstall</span>
                  <FolderGit2 className="w-4 h-4 text-[#38BDF8]" />
                </div>
                <p className="text-lg font-semibold text-[#E6EDF3] tabular-nums">1.0.0 → 1.0.1+</p>
                <p className="text-xs text-[#9BA7B4] mt-1">
                  Keystore persisten + version.properties auto-increment di GitHub Actions.
                </p>
              </div>
            </section>

            {/* Verified Gradle Stack & 16 Sidebar Modules */}
            <section className="grid grid-cols-1 lg:grid-cols-12 gap-6">
              <div className="lg:col-span-5 bg-[#161B22] border border-[#30363D] rounded-xl p-6">
                <div className="flex items-center justify-between mb-4">
                  <h2 className="text-base font-semibold text-[#E6EDF3]">Dependency Terverifikasi</h2>
                  <button
                    type="button"
                    onClick={() => openFileInExplorer('gradle/libs.versions.toml')}
                    className="text-xs text-[#38BDF8] hover:underline"
                  >
                    Buka libs.versions.toml
                  </button>
                </div>
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-xs">
                    <thead>
                      <tr className="border-b border-[#30363D] text-[#9BA7B4]">
                        <th className="py-2 pr-3 font-medium">Komponen</th>
                        <th className="py-2 pr-3 font-medium">Koordinat</th>
                        <th className="py-2 text-right font-medium">Versi</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-[#30363D]/60">
                      {VERIFIED_STACK.map((row) => (
                        <tr key={row.component}>
                          <td className="py-2.5 pr-3 text-[#E6EDF3] font-medium">{row.component}</td>
                          <td className="py-2.5 pr-3 font-mono text-[#9BA7B4]">{row.artifact}</td>
                          <td className="py-2.5 text-right font-mono text-[#34D399] tabular-nums">
                            {row.version}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>

              <div className="lg:col-span-7 bg-[#161B22] border border-[#30363D] rounded-xl p-6">
                <div className="flex items-center justify-between mb-4">
                  <h2 className="text-base font-semibold text-[#E6EDF3]">16 Modul Sidebar Optimust</h2>
                  <button
                    type="button"
                    onClick={() => setActiveTab('blueprint')}
                    className="text-xs text-[#38BDF8] hover:underline"
                  >
                    Uji di UI Blueprint
                  </button>
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-2.5 text-xs">
                  {SIDEBAR_MODULES.map((m) => (
                    <button
                      key={m.id}
                      type="button"
                      onClick={() => {
                        setBlueprintModuleId(m.id);
                        setActiveTab('blueprint');
                      }}
                      className="text-left py-2 border-b border-[#30363D]/50 hover:border-[#38BDF8] transition-colors group"
                    >
                      <div className="flex items-center justify-between">
                        <span className="font-semibold text-[#E6EDF3] group-hover:text-[#38BDF8]">
                          {String(m.id).padStart(2, '0')}. {m.name}
                        </span>
                      </div>
                      <p className="text-[#9BA7B4] mt-0.5 line-clamp-1">{m.role}</p>
                    </button>
                  ))}
                </div>
              </div>
            </section>
          </div>
        )}

        {activeTab === 'blueprint' && (
          <div className="space-y-6">
            <div className="bg-[#161B22] border border-[#30363D] rounded-xl p-4 flex flex-wrap items-center justify-between gap-4">
              <div>
                <h1 className="text-lg font-semibold text-[#E6EDF3]">
                  Material 3 Compose UI Blueprint & Safety Flow Tester
                </h1>
                <p className="text-xs text-[#9BA7B4]">
                  Pratinjau arsitektur layar tablet/smartphone dan alur konfirmasi wajib (bukan pembacaan hardware browser).
                </p>
              </div>
              <div className="flex flex-wrap items-center gap-2">
                <button
                  type="button"
                  onClick={() => setBlueprintDevice('tablet')}
                  className={`inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-md border ${
                    blueprintDevice === 'tablet'
                      ? 'bg-[#0C4A6E] text-[#E0F2FE] border-[#38BDF8]'
                      : 'bg-[#0D1117] text-[#9BA7B4] border-[#30363D]'
                  }`}
                >
                  <Tablet className="w-3.5 h-3.5" />
                  <span>Tab A9 Landscape</span>
                </button>
                <button
                  type="button"
                  onClick={() => setBlueprintDevice('phone')}
                  className={`inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-md border ${
                    blueprintDevice === 'phone'
                      ? 'bg-[#0C4A6E] text-[#E0F2FE] border-[#38BDF8]'
                      : 'bg-[#0D1117] text-[#9BA7B4] border-[#30363D]'
                  }`}
                >
                  <Smartphone className="w-3.5 h-3.5" />
                  <span>Smartphone</span>
                </button>
                <button
                  type="button"
                  onClick={() => setShizukuConnected((v) => !v)}
                  className="px-3 py-1.5 text-xs font-medium rounded-md border border-[#30363D] bg-[#0D1117] text-[#E6EDF3] hover:border-[#34D399]"
                >
                  Shizuku: {shizukuConnected ? 'Connected' : 'Unavailable'}
                </button>
                <button
                  type="button"
                  onClick={() => setSdMounted((v) => !v)}
                  className="px-3 py-1.5 text-xs font-medium rounded-md border border-[#30363D] bg-[#0D1117] text-[#E6EDF3] hover:border-[#FBBF24]"
                >
                  SD Card: {sdMounted ? 'Mounted' : 'Removed'}
                </button>
              </div>
            </div>

            <div
              className={`mx-auto bg-[#0D1117] border border-[#30363D] rounded-2xl overflow-hidden transition-all ${
                blueprintDevice === 'phone' ? 'max-w-[420px]' : 'w-full'
              }`}
            >
              <div className="grid grid-cols-1 md:grid-cols-12 min-h-[540px]">
                {blueprintDevice === 'tablet' && (
                  <aside className="md:col-span-3 bg-[#161B22] border-r border-[#30363D] p-3">
                    <div className="px-3 py-2 border-b border-[#30363D] mb-2">
                      <div className="text-sm font-bold text-[#38BDF8]">OPTIMUST</div>
                      <div className="text-xs text-[#9BA7B4] font-mono">v1.0.0 · harissabtulibur</div>
                    </div>
                    <div className="space-y-0.5 max-h-[460px] overflow-y-auto">
                      {SIDEBAR_MODULES.map((m) => (
                        <button
                          key={m.id}
                          type="button"
                          onClick={() => setBlueprintModuleId(m.id)}
                          className={`w-full text-left px-3 py-2 rounded-lg text-xs font-medium transition-colors ${
                            blueprintModuleId === m.id
                              ? 'bg-[#0C4A6E] text-[#E0F2FE]'
                              : 'text-[#9BA7B4] hover:bg-[#1F2630] hover:text-[#E6EDF3]'
                          }`}
                        >
                          {m.name}
                        </button>
                      ))}
                    </div>
                  </aside>
                )}

                <div className={blueprintDevice === 'tablet' ? 'md:col-span-9 p-6' : 'col-span-12 p-5'}>
                  {blueprintDevice === 'phone' && (
                    <div className="mb-4 flex items-center gap-2 overflow-x-auto pb-2 border-b border-[#30363D]">
                      {SIDEBAR_MODULES.map((m) => (
                        <button
                          key={m.id}
                          type="button"
                          onClick={() => setBlueprintModuleId(m.id)}
                          className={`px-2.5 py-1 text-xs rounded-md whitespace-nowrap shrink-0 ${
                            blueprintModuleId === m.id
                              ? 'bg-[#0C4A6E] text-[#E0F2FE]'
                              : 'bg-[#161B22] text-[#9BA7B4]'
                          }`}
                        >
                          {m.name}
                        </button>
                      ))}
                    </div>
                  )}

                  <div className="flex items-start justify-between gap-4 mb-5">
                    <div>
                      <h2 className="text-xl font-semibold text-[#E6EDF3]">{activeBlueprintModule.name}</h2>
                      <p className="text-xs text-[#9BA7B4] mt-1">{activeBlueprintModule.role}</p>
                    </div>
                    <button
                      type="button"
                      onClick={() => {
                        const fileMap: Record<number, string> = {
                          1: 'app/src/main/kotlin/com/harissabtulibur/optimust/ui/screens/DashboardAndMemoryScreens.kt',
                          2: 'app/src/main/kotlin/com/harissabtulibur/optimust/system/RamMonitorEngine.kt',
                          3: 'app/src/main/kotlin/com/harissabtulibur/optimust/system/RamMonitorEngine.kt',
                          4: 'app/src/main/kotlin/com/harissabtulibur/optimust/system/AppAnalyzerEngine.kt',
                          5: 'app/src/main/kotlin/com/harissabtulibur/optimust/ui/screens/AppsAndProtectionScreens.kt',
                          6: 'app/src/main/kotlin/com/harissabtulibur/optimust/system/ChromeManagerEngine.kt',
                          7: 'app/src/main/kotlin/com/harissabtulibur/optimust/system/AppAnalyzerEngine.kt',
                          8: 'app/src/main/kotlin/com/harissabtulibur/optimust/system/SystemInfoEngine.kt',
                          9: 'app/src/main/kotlin/com/harissabtulibur/optimust/system/StorageCenterEngine.kt',
                          10: 'app/src/main/kotlin/com/harissabtulibur/optimust/system/SdCardCheckerEngine.kt',
                          11: 'app/src/main/kotlin/com/harissabtulibur/optimust/system/StorageBenchmarkEngine.kt',
                          12: 'app/src/main/kotlin/com/harissabtulibur/optimust/system/StorageCleanerEngine.kt',
                          13: 'app/src/main/kotlin/com/harissabtulibur/optimust/data/local/OptimustDao.kt',
                          14: 'app/src/main/kotlin/com/harissabtulibur/optimust/system/LocalNotificationHelper.kt',
                          15: 'app/src/main/kotlin/com/harissabtulibur/optimust/data/prefs/SettingsRepository.kt',
                          16: 'app/src/main/kotlin/com/harissabtulibur/optimust/ui/screens/UtilityScreens.kt',
                        };
                        openFileInExplorer(fileMap[activeBlueprintModule.id] ?? 'README.md');
                      }}
                      className="px-3 py-1.5 text-xs font-medium rounded-lg border border-[#30363D] bg-[#161B22] text-[#38BDF8] hover:border-[#38BDF8] whitespace-nowrap shrink-0"
                    >
                      Lihat Kode Kotlin
                    </button>
                  </div>

                  {/* Interactive safety demonstration for SD Card Checker & Shizuku */}
                  {blueprintModuleId === 10 ? (
                    <div className="space-y-4">
                      <div className="bg-[#161B22] border border-[#30363D] rounded-xl p-4">
                        <div className="text-sm font-semibold text-[#E6EDF3]">
                          Opsi A — Quick Metadata Check (Baca-Saja)
                        </div>
                        <p className="text-xs text-[#9BA7B4] mt-1">
                          Tidak menulis file, tidak menghapus data, tidak memformat kartu. Status:{' '}
                          <span className="font-mono text-[#E6EDF3]">
                            {sdMounted ? 'Informasi terbaca' : 'Belum dapat diverifikasi (SD tidak terpasang)'}
                          </span>
                        </p>
                        <p className="text-xs text-[#FBBF24] mt-2">
                          Metadata hanya menunjukkan kapasitas yang dilaporkan kartu dan sistem operasi. Kartu SD palsu
                          dapat melaporkan kapasitas 128 GB meskipun kapasitas flash fisiknya jauh lebih kecil. Karena itu,
                          pemeriksaan metadata tidak dapat membuktikan keaslian kapasitas kartu.
                        </p>
                      </div>

                      <div className="bg-[#161B22] border border-[#30363D] rounded-xl p-4">
                        <div className="text-sm font-semibold text-[#E6EDF3]">
                          Opsi B — Real Capacity Read-Write Test (SAF)
                        </div>
                        <p className="text-xs text-[#9BA7B4] mt-1">
                          Menguji blok pseudorandom 512 KB + checksum SHA-256 pada folder khusus{' '}
                          <span className="font-mono text-[#E6EDF3]">Optimust_Capacity_Test</span>.
                        </p>
                        <div className="mt-3 flex flex-wrap gap-2">
                          <button
                            type="button"
                            disabled={!sdMounted}
                            onClick={() => {
                              setSdConsentChecked(false);
                              setShowSdModal(true);
                            }}
                            className="px-3 py-2 text-xs font-semibold rounded-lg bg-[#DC2626] text-white disabled:opacity-40"
                          >
                            Uji Pop-up Peringatan Wajib Opsi B
                          </button>
                        </div>
                        {sdBlueprintResult && (
                          <p className="mt-3 text-xs text-[#34D399] font-mono">{sdBlueprintResult}</p>
                        )}
                      </div>
                    </div>
                  ) : (
                    <div className="space-y-4">
                      <div className="bg-[#161B22] border border-[#30363D] rounded-xl p-4">
                        <div className="text-xs text-[#9BA7B4] mb-2">Perilaku Real API di Perangkat Android</div>
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
                          <div className="p-3 rounded-lg bg-[#0D1117] border border-[#30363D]">
                            <div className="text-[#9BA7B4]">Status Shizuku</div>
                            <div className="font-mono mt-1 text-[#E6EDF3]">
                              {shizukuConnected
                                ? 'Terhubung (ADB UID 2000 / Root UID 0)'
                                : 'Tidak aktif — pemantauan dasar tetap berjalan via API Android standar'}
                            </div>
                          </div>
                          <div className="p-3 rounded-lg bg-[#0D1117] border border-[#30363D]">
                            <div className="text-[#9BA7B4]">Status Media SD Card</div>
                            <div className="font-mono mt-1 text-[#E6EDF3]">
                              {sdMounted ? 'Terpasang (SAF Ready)' : 'Dilepas / Tidak terdeteksi'}
                            </div>
                          </div>
                        </div>
                      </div>

                      <div className="bg-[#161B22] border border-[#30363D] rounded-xl p-4">
                        <div className="text-sm font-semibold text-[#E6EDF3] mb-1">
                          Contoh Banner Batas Aplikasi Aktif (Non-Destruktif)
                        </div>
                        <p className="text-xs text-[#9BA7B4]">
                          "Batas aplikasi aktif telah terlampaui. Silakan pilih aplikasi yang ingin dihentikan atau
                          lanjutkan tanpa perubahan." — Optimust tidak pernah menghentikan aplikasi secara otomatis.
                        </p>
                      </div>
                    </div>
                  )}
                </div>
              </div>
            </div>
          </div>
        )}

        {activeTab === 'source' && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
            <aside className="lg:col-span-4 bg-[#161B22] border border-[#30363D] rounded-xl p-4">
              <div className="flex items-center justify-between mb-3">
                <h2 className="text-sm font-semibold text-[#E6EDF3]">
                  Source Tree ({filteredFiles.length})
                </h2>
                <span className="text-xs font-mono text-[#9BA7B4]">/android-optimust</span>
              </div>

              <div className="relative mb-3">
                <Search className="w-4 h-4 text-[#9BA7B4] absolute left-3 top-2.5" />
                <input
                  type="text"
                  value={fileSearch}
                  onChange={(e) => setFileSearch(e.target.value)}
                  placeholder="Cari file Kotlin / Gradle..."
                  className="w-full pl-9 pr-3 py-2 text-xs rounded-lg bg-[#0D1117] border border-[#30363D] text-[#E6EDF3] placeholder:text-[#9BA7B4] focus:outline-none focus:border-[#38BDF8]"
                />
              </div>

              <div className="flex flex-wrap gap-1.5 mb-3">
                {categories.map((cat) => (
                  <button
                    key={cat}
                    type="button"
                    onClick={() => setSelectedCategory(cat)}
                    className={`px-2.5 py-1 text-xs rounded-md transition-colors ${
                      selectedCategory === cat
                        ? 'bg-[#0C4A6E] text-[#E0F2FE]'
                        : 'bg-[#0D1117] text-[#9BA7B4] hover:text-[#E6EDF3]'
                    }`}
                  >
                    {cat}
                  </button>
                ))}
              </div>

              {manifestError ? (
                <p className="text-xs text-[#F87171]">{manifestError}</p>
              ) : (
                <div className="space-y-1 max-h-[540px] overflow-y-auto pr-1">
                  {filteredFiles.map((file) => (
                    <button
                      key={file.path}
                      type="button"
                      onClick={() => setSelectedFilePath(file.path)}
                      className={`w-full text-left px-3 py-2 rounded-lg text-xs transition-colors ${
                        selectedFilePath === file.path
                          ? 'bg-[#1F2630] text-[#38BDF8] border border-[#30363D]'
                          : 'text-[#9BA7B4] hover:bg-[#0D1117] hover:text-[#E6EDF3]'
                      }`}
                    >
                      <div className="font-mono truncate">{file.path}</div>
                      <div className="text-[11px] text-[#9BA7B4]/80 mt-0.5 tabular-nums">
                        {file.category} · {(file.sizeBytes / 1024).toFixed(1)} KB
                      </div>
                    </button>
                  ))}
                </div>
              )}
            </aside>

            <section className="lg:col-span-8 bg-[#161B22] border border-[#30363D] rounded-xl overflow-hidden">
              <div className="px-4 py-3 border-b border-[#30363D] flex items-center justify-between gap-4">
                <div className="font-mono text-xs text-[#E6EDF3] truncate">{selectedFilePath}</div>
                <button
                  type="button"
                  onClick={handleCopyCode}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-md border border-[#30363D] bg-[#0D1117] text-[#E6EDF3] hover:border-[#38BDF8] whitespace-nowrap shrink-0"
                >
                  {copiedPath ? <Check className="w-3.5 h-3.5 text-[#34D399]" /> : <Copy className="w-3.5 h-3.5" />}
                  <span>{copiedPath ? 'Tersalin' : 'Salin Kode'}</span>
                </button>
              </div>
              <pre className="p-4 text-xs font-mono text-[#E6EDF3] overflow-x-auto max-h-[640px] leading-relaxed bg-[#0D1117]">
                {loadingFile ? 'Memuat file...' : fileContent}
              </pre>
            </section>
          </div>
        )}

        {activeTab === 'cicd' && (
          <div className="space-y-6">
            <section className="bg-[#161B22] border border-[#30363D] rounded-xl p-6">
              <div className="flex flex-wrap items-start justify-between gap-4">
                <div>
                  <h1 className="text-xl font-bold text-[#E6EDF3]">
                    Otomatisasi Build GitHub & Update APK Tanpa Install Ulang
                  </h1>
                  <p className="text-sm text-[#9BA7B4] mt-1 max-w-3xl">
                    Setiap push revisi ke GitHub menjalankan <span className="font-mono text-[#E6EDF3]">.github/workflows/build-apk.yml</span>,
                    menaikkan patch versi (<span className="font-mono text-[#34D399]">1.0.0 → 1.0.1</span>) dan{' '}
                    <span className="font-mono text-[#E6EDF3]">VERSION_CODE</span>, menandatangani dengan keystore yang sama,
                    lalu merilis <span className="font-mono text-[#38BDF8]">optimust.apk</span>.
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => setSimVersionPatch((p) => p + 1)}
                  className="px-4 py-2 text-xs font-semibold rounded-lg bg-[#38BDF8] text-[#062130] hover:bg-[#7DD3FC] whitespace-nowrap shrink-0"
                >
                  Simulasikan Push Revisi Berikutnya
                </button>
              </div>

              <div className="mt-6 grid grid-cols-1 md:grid-cols-3 gap-4">
                <div className="p-4 rounded-xl bg-[#0D1117] border border-[#30363D]">
                  <div className="text-xs text-[#9BA7B4]">version.properties Saat Ini</div>
                  <div className="mt-2 font-mono text-lg text-[#34D399] tabular-nums">
                    v1.0.{simVersionPatch} (code {simVersionPatch + 1})
                  </div>
                  <p className="text-xs text-[#9BA7B4] mt-1">
                    Android mengizinkan update menimpa APK lama selama <span className="font-mono">versionCode</span> terus naik.
                  </p>
                </div>

                <div className="p-4 rounded-xl bg-[#0D1117] border border-[#30363D]">
                  <div className="text-xs text-[#9BA7B4]">Signing Key Persisten</div>
                  <div className="mt-2 font-mono text-lg text-[#E6EDF3]">OPTIMUST_KEYSTORE_BASE64</div>
                  <p className="text-xs text-[#9BA7B4] mt-1">
                    Menjaga tanda tangan kriptografis APK tetap identik di setiap build sehingga data Room & pengaturan aman.
                  </p>
                </div>

                <div className="p-4 rounded-xl bg-[#0D1117] border border-[#30363D]">
                  <div className="text-xs text-[#9BA7B4]">Nama File Output</div>
                  <div className="mt-2 font-mono text-lg text-[#38BDF8]">optimust.apk</div>
                  <p className="text-xs text-[#9BA7B4] mt-1">
                    Dikonfigurasi di <span className="font-mono">app/build.gradle.kts</span> dan diunggah ke GitHub Releases.
                  </p>
                </div>
              </div>
            </section>

            <section className="grid grid-cols-1 lg:grid-cols-2 gap-6">
              <div className="bg-[#161B22] border border-[#30363D] rounded-xl p-6">
                <h2 className="text-base font-semibold text-[#E6EDF3] mb-3">
                  Langkah Setup GitHub Repository Secrets (1x Saja)
                </h2>
                <ol className="space-y-3 text-sm text-[#9BA7B4] list-decimal list-inside">
                  <li>
                    Ekstrak <span className="font-mono text-[#E6EDF3]">optimust-android-project.zip</span> lalu push seluruh isi
                    folder ke repository GitHub Anda (pastikan folder <span className="font-mono">.github/workflows/</span> berada di root repo).
                  </li>
                  <li>
                    Buat keystore rilis satu kali via <span className="font-mono text-[#E6EDF3]">keytool</span> dan konversi ke Base64.
                  </li>
                  <li>
                    Tambahkan 4 Secrets di GitHub (<span className="font-mono">Settings → Secrets and variables → Actions</span>):
                    <span className="block font-mono text-xs text-[#E6EDF3] mt-1">
                      OPTIMUST_KEYSTORE_BASE64 · OPTIMUST_KEYSTORE_PASSWORD · OPTIMUST_KEY_ALIAS · OPTIMUST_KEY_PASSWORD
                    </span>
                  </li>
                  <li>
                    Setiap ada revisi kode baru yang di-push ke <span className="font-mono">main</span>, GitHub Actions otomatis
                    menaikkan versi menjadi <span className="font-mono text-[#34D399]">1.0.1</span>, <span className="font-mono text-[#34D399]">1.0.2</span>, dst. dan
                    menyediakan <span className="font-mono text-[#38BDF8]">optimust.apk</span> yang bisa langsung di-update di tablet tanpa uninstall.
                  </li>
                </ol>
              </div>

              <div className="bg-[#161B22] border border-[#30363D] rounded-xl p-6 flex flex-col justify-between">
                <div>
                  <h2 className="text-base font-semibold text-[#E6EDF3] mb-3">
                    File Workflow & Build Terkait
                  </h2>
                  <div className="space-y-2 text-xs">
                    {[
                      '.github/workflows/build-apk.yml',
                      'version.properties',
                      'app/build.gradle.kts',
                      'README.md',
                    ].map((filePath) => (
                      <button
                        key={filePath}
                        type="button"
                        onClick={() => openFileInExplorer(filePath)}
                        className="w-full flex items-center justify-between px-3 py-2.5 rounded-lg bg-[#0D1117] border border-[#30363D] hover:border-[#38BDF8] text-left"
                      >
                        <span className="font-mono text-[#E6EDF3]">{filePath}</span>
                        <span className="text-[#38BDF8]">Buka File</span>
                      </button>
                    ))}
                  </div>
                </div>
                <div className="mt-4 pt-4 border-t border-[#30363D] flex items-center gap-2 text-xs text-[#9BA7B4]">
                  <Info className="w-4 h-4 text-[#38BDF8] shrink-0" />
                  <span>
                    Jika Secrets belum diatur, workflow tetap dapat menguji kompilasi dengan keystore fallback sementara dengan peringatan di log CI.
                  </span>
                </div>
              </div>
            </section>
          </div>
        )}
      </main>

      {/* Mandatory SD Card Checker Option B Warning Modal (Blueprint Safety Gate) */}
      {showSdModal && (
        <div className="fixed inset-0 z-50 bg-black/75 flex items-center justify-center p-4">
          <div className="max-w-lg w-full bg-[#161B22] border border-[#30363D] rounded-xl p-6 space-y-4">
            <h3 className="text-lg font-bold text-[#F87171]">PERINGATAN: TES BACA-TULIS KARTU SD</h3>
            <div className="text-xs text-[#E6EDF3] space-y-2 leading-relaxed">
              <p>
                Tes ini akan menulis data sementara ke kartu SD dan membaca ulang data tersebut untuk memverifikasi
                kapasitas sebenarnya.
              </p>
              <p className="font-semibold text-[#FBBF24]">Peringatan risiko:</p>
              <ul className="list-disc list-inside space-y-1 text-[#9BA7B4]">
                <li>Proses ini menggunakan ruang kosong pada kartu SD.</li>
                <li>Jangan mencabut kartu SD selama pengujian.</li>
                <li>
                  Gangguan daya, kerusakan kartu, kegagalan sistem, atau kesalahan media penyimpanan dapat menyebabkan
                  kehilangan atau kerusakan data.
                </li>
                <li>Selalu cadangkan file penting sebelum memulai.</li>
                <li>
                  File tes yang dibuat Optimust akan dibersihkan setelah proses selesai jika pengguna menyetujui
                  pembersihannya.
                </li>
                <li>Optimust tidak boleh menghapus file pribadi pengguna.</li>
              </ul>
            </div>

            <label className="flex items-start gap-2.5 text-xs text-[#E6EDF3] cursor-pointer pt-1">
              <input
                type="checkbox"
                checked={sdConsentChecked}
                onChange={(e) => setSdConsentChecked(e.target.checked)}
                className="mt-0.5 rounded border-[#30363D]"
              />
              <span>Saya memahami risiko dan sudah mencadangkan data penting.</span>
            </label>

            <div className="flex items-center justify-end gap-3 pt-2">
              <button
                type="button"
                onClick={() => setShowSdModal(false)}
                className="px-4 py-2 text-xs font-medium rounded-lg border border-[#30363D] text-[#E6EDF3]"
              >
                Batalkan
              </button>
              <button
                type="button"
                disabled={!sdConsentChecked}
                onClick={() => {
                  setShowSdModal(false);
                  setSdBlueprintResult(
                    'Persetujuan diterima: SdCardCheckerEngine.runRealCapacityTest() hanya dijalankan setelah checkbox ini dicentang.'
                  );
                }}
                className="px-4 py-2 text-xs font-semibold rounded-lg bg-[#DC2626] text-white disabled:opacity-40"
              >
                Saya Mengerti, Lanjutkan
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
