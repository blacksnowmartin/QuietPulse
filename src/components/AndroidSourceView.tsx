import { useMemo, useState } from 'react';
import { Check, Copy, FileCode2, FolderTree } from 'lucide-react';

const rawModules = import.meta.glob(
  [
    '/gradle/libs.versions.toml',
    '/settings.gradle.kts',
    '/build.gradle.kts',
    '/app/build.gradle.kts',
    '/app/src/main/AndroidManifest.xml',
    '/app/src/main/res/values/*.xml',
    '/app/src/main/java/**/*.kt',
    '/app/src/test/java/**/*.kt',
  ],
  { query: '?raw', import: 'default', eager: true }
) as Record<string, string>;

export function AndroidSourceView() {
  const files = useMemo(() => {
    return Object.entries(rawModules)
      .map(([path, content]) => ({
        path: path.startsWith('/') ? path.slice(1) : path,
        content,
      }))
      .sort((a, b) => a.path.localeCompare(b.path));
  }, []);

  const [selectedPath, setSelectedPath] = useState<string>(
    files.find((f) => f.path.endsWith('RuleMatchingEngine.kt'))?.path ?? files[0]?.path ?? ''
  );
  const [copied, setCopied] = useState(false);

  const activeFile = files.find((f) => f.path === selectedPath) ?? files[0];

  const handleCopy = async () => {
    if (!activeFile) return;
    await navigator.clipboard.writeText(activeFile.content);
    setCopied(true);
    setTimeout(() => setCopied(false), 1800);
  };

  return (
    <div className="grid grid-cols-1 lg:grid-cols-12 gap-4 h-[740px]">
      <div className="lg:col-span-4 bg-[#13151B] border border-white/[0.08] rounded-2xl flex flex-col overflow-hidden">
        <div className="px-4 py-3 border-b border-white/[0.08] flex items-center justify-between">
          <div className="flex items-center gap-2">
            <FolderTree className="w-4 h-4 text-amber-400" />
            <span className="text-sm font-semibold text-[#F1F2F4]">Project Files</span>
          </div>
          <span className="text-xs font-mono-tnum text-[#9CA3AF]">{files.length} files</span>
        </div>
        <div className="overflow-y-auto p-2 space-y-0.5 flex-1">
          {files.map((file) => {
            const isSelected = file.path === activeFile?.path;
            const shortName = file.path.split('/').pop() ?? file.path;
            const parentDir = file.path.includes('/')
              ? file.path.slice(0, file.path.lastIndexOf('/'))
              : '';
            return (
              <button
                key={file.path}
                onClick={() => setSelectedPath(file.path)}
                className={`w-full text-left px-3 py-2 rounded-xl transition-colors flex flex-col gap-0.5 min-h-[44px] ${
                  isSelected
                    ? 'bg-amber-500/15 text-amber-200 border border-amber-500/30'
                    : 'text-[#D1D5DB] hover:bg-white/[0.04] border border-transparent'
                }`}
              >
                <div className="flex items-center gap-2">
                  <FileCode2 className="w-3.5 h-3.5 shrink-0 text-amber-400/80" />
                  <span className="text-xs font-medium truncate">{shortName}</span>
                </div>
                {parentDir && (
                  <span className="text-[11px] font-mono-tnum text-[#6B7280] truncate pl-5">
                    {parentDir}
                  </span>
                )}
              </button>
            );
          })}
        </div>
      </div>

      <div className="lg:col-span-8 bg-[#13151B] border border-white/[0.08] rounded-2xl flex flex-col overflow-hidden">
        <div className="px-4 py-3 border-b border-white/[0.08] flex items-center justify-between gap-4">
          <span className="text-xs font-mono-tnum text-[#E5E7EB] truncate">
            {activeFile?.path}
          </span>
          <button
            onClick={handleCopy}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-[#1A1D26] hover:bg-[#232734] border border-white/[0.08] text-xs font-medium text-[#F1F2F4] transition-colors shrink-0 whitespace-nowrap"
          >
            {copied ? (
              <>
                <Check className="w-3.5 h-3.5 text-emerald-400" />
                Copied
              </>
            ) : (
              <>
                <Copy className="w-3.5 h-3.5 text-amber-400" />
                Copy File
              </>
            )}
          </button>
        </div>
        <pre className="flex-1 overflow-auto p-4 text-xs leading-relaxed font-mono-tnum text-[#E5E7EB] bg-[#0B0C10]/60">
          <code>{activeFile?.content}</code>
        </pre>
      </div>
    </div>
  );
}
