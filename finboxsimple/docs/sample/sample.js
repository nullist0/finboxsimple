import React, { useState, useRef } from 'react';
import {
  FolderOpen,
  CheckCircle2,
  EyeOff,
  Clock,
  X,
  Check,
  Image as ImageIcon,
  ShieldAlert,
  FileImage,
  MoreVertical,
  Plus,
  Trash2,
  FolderPlus,
  RotateCcw,
  ArrowLeft
} from 'lucide-react';

// ==========================================
// 🎨 Material Design 3 (M3) Design System
// ==========================================
const m3 = {
  color: {
    primary: 'text-indigo-600',
    onPrimary: 'text-white',
    primaryBg: 'bg-indigo-600',
    primaryContainer: 'bg-indigo-100',
    onPrimaryContainer: 'text-indigo-900',

    surface: 'bg-slate-50',
    surfaceContainerLow: 'bg-slate-100',
    surfaceContainer: 'bg-slate-200',
    surfaceContainerHigh: 'bg-slate-300',

    onSurface: 'text-slate-900',
    onSurfaceVariant: 'text-slate-600',
    outlineVariant: 'border-slate-300',

    // Selection Colors
    secondaryContainer: 'bg-indigo-200',
    onSecondaryContainer: 'text-indigo-900',
  },
  typography: {
    titleLarge: 'text-[22px] leading-[28px] font-normal',
    labelLarge: 'text-[14px] leading-[20px] font-medium',
    bodyLarge: 'text-[16px] leading-[24px] font-normal',
    bodyMedium: 'text-[14px] leading-[20px] font-normal',
  },
  shape: {
    medium: 'rounded-xl',
    extraLarge: 'rounded-3xl',
  }
};

const initialImages = [
  { id: 1, name: 'IMG_20231024_001.jpg', size: '2.4 MB', url: 'https://images.unsplash.com/photo-1682687220742-aba13b6e50ba?auto=format&fit=crop&q=80&w=400&h=400', date: 'Oct 24, 2023', state: 'pending', folder: '/Internal Storage/DCIM/Camera' },
  { id: 2, name: 'Screenshot_UI_v2.png', size: '1.1 MB', url: 'https://images.unsplash.com/photo-1551288049-bebda4e38f71?auto=format&fit=crop&q=80&w=400&h=400', date: 'Oct 20, 2023', state: 'keep', folder: '/Internal Storage/Pictures/Screenshots' },
  { id: 3, name: 'blur_test_01.jpg', size: '4.5 MB', url: 'https://images.unsplash.com/photo-1604537466158-719b1972027b?auto=format&fit=crop&q=80&w=400&h=400', date: 'Oct 15, 2023', state: 'hidden', folder: '/Internal Storage/DCIM/Camera' },
  { id: 4, name: 'cat_meme_saved.png', size: '800 KB', url: 'https://images.unsplash.com/photo-1514888286974-6c03e2ca1dba?auto=format&fit=crop&q=80&w=400&h=400', date: 'Oct 25, 2023', state: 'pending', folder: '/Internal Storage/Pictures/Screenshots' },
  { id: 5, name: 'Vacation_01.jpg', size: '3.2 MB', url: 'https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&q=80&w=400&h=400', date: 'Oct 26, 2023', state: 'pending', folder: '/Internal Storage/DCIM/Camera' },
];

const initialDirectories = [
  '/Internal Storage/DCIM/Camera',
  '/Internal Storage/Pictures/Screenshots'
];

const mockAvailableFolders = [
  { path: '/SD Card/Download/Images', hasHistory: true },
  { path: '/Internal Storage/KakaoTalk', hasHistory: true },
  { path: '/Internal Storage/DCIM/Video', hasHistory: false },
];

export default function App() {
  const [images, setImages] = useState(initialImages);
  const [currentTab, setCurrentTab] = useState('pending');
  const [directories, setDirectories] = useState(initialDirectories);
  const [currentDirectory, setCurrentDirectory] = useState(initialDirectories[0]);

  // Selection States
  const [selectedIds, setSelectedIds] = useState([]);
  const isSelectionMode = selectedIds.length > 0;

  // UI Dialog/Snackbar States
  const [viewingImage, setViewingImage] = useState(null);

  // 💡 단일 상태(Single State)로 다이얼로그 관리: 절대 겹치지 않음을 보장
  const [dialog, setDialog] = useState({ type: null, payload: null });

  const [snackbar, setSnackbar] = useState({ show: false, message: '' });

  // 롱클릭 시뮬레이션을 위한 타이머 레퍼런스
  const pressTimer = useRef(null);

  // ==========================================
  // ⚙️ Logic Handlers
  // ==========================================
  const filteredImages = images.filter(img => img.state === currentTab && img.folder === currentDirectory);

  const showSnackbar = (message) => {
    setSnackbar({ show: true, message });
    setTimeout(() => setSnackbar({ show: false, message: '' }), 3000);
  };

  const closeDialog = () => setDialog({ type: null, payload: null });

  // 📁 폴더 추가 플로우
  const handleSelectFolderToAdd = (folderObj) => {
    if (folderObj.hasHistory) {
      setDialog({ type: 'RESTORE', payload: folderObj }); // 겹치지 않고 다이얼로그 전환
    } else {
      confirmAddFolder(folderObj.path, false);
    }
  };

  const confirmAddFolder = (path, restoreHistory) => {
    setDirectories([...directories, path]);
    setCurrentDirectory(path);
    closeDialog();
    showSnackbar(restoreHistory ? `'${path.split('/').pop()}' 설정 복구됨` : `'${path.split('/').pop()}' 추가됨`);
  };

  // 🗑️ 폴더 삭제 플로우
  const confirmDeleteFolder = (path, restoreHidden) => {
    if (restoreHidden) {
      setImages(prev => prev.map(img =>
        (img.folder === path && img.state === 'hidden') ? { ...img, state: 'pending' } : img
      ));
    }
    const newDirs = directories.filter(d => d !== path);
    setDirectories(newDirs);
    if (currentDirectory === path) {
      setCurrentDirectory(newDirs.length > 0 ? newDirs[0] : '');
    }
    closeDialog();
    showSnackbar(restoreHidden ? '숨김 해제 후 삭제됨' : '유지한 채로 삭제됨');
  };

  // 다중 선택 토글
  const toggleSelection = (id) => {
    setSelectedIds(prev =>
      prev.includes(id) ? prev.filter(i => i !== id) : [...prev, id]
    );
  };

  // 일괄 상태 변경
  const handleBulkStateChange = (newState) => {
    setImages(prev => prev.map(img =>
      selectedIds.includes(img.id) ? { ...img, state: newState } : img
    ));
    const stateNames = { pending: '미처리', keep: '유지', hidden: '숨김' };
    showSnackbar(`${selectedIds.length}개 항목이 ${stateNames[newState]} 상태로 변경되었습니다.`);
    setSelectedIds([]); // 선택 모드 해제
  };

  // 단일 항목 상태 변경
  const handleSingleStateChange = (img, newState) => {
    setImages(prev => prev.map(i => i.id === img.id ? { ...i, state: newState } : i));
    const stateNames = { pending: '미처리', keep: '유지', hidden: '숨김' };
    showSnackbar(`'${img.name}' 항목이 ${stateNames[newState]} 상태로 변경됨`);
    setViewingImage(null);
  };

  // 롱클릭 및 클릭 핸들러
  const handleItemTouchStart = (img) => {
    pressTimer.current = setTimeout(() => {
      if (!isSelectionMode) toggleSelection(img.id);
    }, 500); // 0.5초 롱클릭
  };

  const handleItemTouchEnd = (img) => {
    clearTimeout(pressTimer.current);
  };

  const handleItemClick = (img) => {
    if (isSelectionMode) {
      toggleSelection(img.id);
    } else {
      setViewingImage(img);
    }
  };

  return (
    <div className="flex justify-center items-center min-h-screen bg-slate-300 p-4 font-sans select-none">
      <div className={`relative w-full max-w-md h-[800px] flex flex-col overflow-hidden ${m3.color.surface} ${m3.shape.extraLarge} shadow-2xl ring-8 ring-slate-800`}>

        {/* 1. 상황별 액션 바 (Selection Mode vs Normal Mode) */}
        <header className={`px-4 h-[64px] flex items-center justify-between transition-colors duration-300 ${isSelectionMode ? m3.color.primaryContainer : m3.color.surface}`}>
          {isSelectionMode ? (
            <>
              <div className="flex items-center gap-4">
                <button onClick={() => setSelectedIds([])} className="p-2 -ml-2 rounded-full hover:bg-black/5">
                  <X size={24} className={m3.color.onPrimaryContainer} />
                </button>
                <span className={`${m3.typography.titleLarge} ${m3.color.onPrimaryContainer}`}>
                  {selectedIds.length}개 선택됨
                </span>
              </div>
              <div className="flex items-center">
                {currentTab !== 'pending' && <button onClick={() => handleBulkStateChange('pending')} className="p-2 rounded-full hover:bg-black/5" title="미처리로 변경"><Clock size={22} className={m3.color.onPrimaryContainer} /></button>}
                {currentTab !== 'keep' && <button onClick={() => handleBulkStateChange('keep')} className="p-2 rounded-full hover:bg-black/5" title="유지로 변경"><CheckCircle2 size={22} className={m3.color.onPrimaryContainer} /></button>}
                {currentTab !== 'hidden' && <button onClick={() => handleBulkStateChange('hidden')} className="p-2 rounded-full hover:bg-black/5" title="숨김으로 변경"><EyeOff size={22} className={m3.color.onPrimaryContainer} /></button>}
              </div>
            </>
          ) : (
            <>
              <div className="flex items-center gap-4 cursor-pointer flex-1" onClick={() => setDialog({ type: 'MANAGER', payload: null })}>
                <FolderOpen size={24} className={m3.color.onSurface} />
                <h1 className={`${m3.typography.titleLarge} ${m3.color.onSurface} truncate`}>
                  {currentDirectory ? currentDirectory.split('/').pop() : '폴더 없음'}
                </h1>
              </div>
              <button className="p-2 rounded-full hover:bg-black/5"><MoreVertical size={24} /></button>
            </>
          )}
        </header>

        {/* 2. M3 Tabs */}
        {!isSelectionMode && (
          <div className={`flex px-4 border-b ${m3.color.outlineVariant}`}>
            {['pending', 'keep', 'hidden'].map((tab) => (
              <button key={tab} onClick={() => setCurrentTab(tab)} className={`flex-1 h-[48px] flex flex-col items-center justify-center relative`}>
                <span className={`${m3.typography.labelLarge} ${currentTab === tab ? m3.color.primary : m3.color.onSurfaceVariant}`}>
                  {tab === 'pending' ? '미처리' : tab === 'keep' ? '유지' : '숨김'}
                </span>
                {currentTab === tab && <div className={`absolute bottom-0 w-[40px] h-[3px] rounded-t-full ${m3.color.primaryBg}`} />}
              </button>
            ))}
          </div>
        )}

        {/* 3. Main List/Grid Area */}
        <main className="flex-1 overflow-y-auto p-2">
          {!currentDirectory ? (
            <div className="flex flex-col items-center justify-center h-full text-slate-400 space-y-4">
               <FolderPlus size={48} opacity={0.5} />
               <p className={m3.typography.bodyLarge}>선택된 폴더가 없습니다.</p>
               <button onClick={() => setDialog({ type: 'MANAGER', payload: null })} className={`px-4 py-2 mt-2 ${m3.color.primaryContainer} ${m3.color.onPrimaryContainer} ${m3.typography.labelLarge} rounded-full`}>폴더 관리</button>
            </div>
          ) : filteredImages.length === 0 ? (
            <div className="flex flex-col items-center justify-center h-full text-slate-400"><ImageIcon size={48} opacity={0.5} /><p className="mt-2">항목이 없습니다.</p></div>
          ) : currentTab === 'keep' ? (
            <div className="grid grid-cols-2 gap-2">
              {filteredImages.map(img => {
                const isSelected = selectedIds.includes(img.id);
                return (
                  <div
                    key={img.id}
                    onMouseDown={() => handleItemTouchStart(img)}
                    onMouseUp={() => handleItemTouchEnd(img)}
                    onClick={() => handleItemClick(img)}
                    className={`relative aspect-square ${m3.shape.medium} overflow-hidden cursor-pointer transition-all ${isSelected ? 'scale-90 ring-4 ring-indigo-500' : 'active:scale-95'}`}
                  >
                    <img src={img.url} className="w-full h-full object-cover" alt="" />
                    {isSelected && (
                      <div className="absolute inset-0 bg-indigo-600/30 flex items-center justify-center">
                        <div className="bg-indigo-600 text-white rounded-full p-1"><Check size={20} strokeWidth={4} /></div>
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          ) : (
            <div className="space-y-1">
              {filteredImages.map(img => {
                const isSelected = selectedIds.includes(img.id);
                return (
                  <div
                    key={img.id}
                    onMouseDown={() => handleItemTouchStart(img)}
                    onMouseUp={() => handleItemTouchEnd(img)}
                    onClick={() => handleItemClick(img)}
                    className={`flex items-center px-4 h-[72px] transition-colors ${isSelected ? m3.color.secondaryContainer : 'hover:bg-slate-100'}`}
                  >
                    <div className={`w-[40px] h-[40px] flex items-center justify-center rounded-full ${isSelected ? m3.color.primaryBg : m3.color.surfaceContainerHigh}`}>
                      {isSelected ? <Check size={24} className="text-white" /> : <FileImage size={24} className={m3.color.onSurfaceVariant} />}
                    </div>
                    <div className="ml-4 flex-1 min-w-0 text-left">
                      <p className={`${m3.typography.bodyLarge} ${isSelected ? m3.color.onSecondaryContainer : m3.color.onSurface} truncate font-medium`}>{img.name}</p>
                      <p className={`${m3.typography.bodyMedium} ${m3.color.onSurfaceVariant}`}>{img.size}</p>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </main>

        {/* 4. Single Image Viewer / Bottom Sheet (Only when not in selection mode) */}
        {viewingImage && !isSelectionMode && (
          viewingImage.state === 'keep' ? (
            <div className="absolute inset-0 z-[100] bg-black animate-fade-in flex flex-col">
              <header className="h-[64px] flex items-center px-4 text-white">
                <button onClick={() => setViewingImage(null)} className="p-2"><X size={24} /></button>
                <span className="ml-4 truncate">{viewingImage.name}</span>
              </header>
              <div className="flex-1 flex items-center justify-center p-4">
                <img src={viewingImage.url} className="max-w-full max-h-full object-contain" alt="" />
              </div>
              <div className="bg-white p-6 rounded-t-3xl flex gap-2">
                {['pending', 'keep', 'hidden'].map(s => (
                  <button key={s} onClick={() => handleSingleStateChange(viewingImage, s)} className={`flex-1 py-4 border rounded-xl font-bold ${viewingImage.state === s ? 'bg-indigo-600 text-white' : ''}`}>
                    {s === 'pending' ? '미처리' : s === 'keep' ? '유지' : '숨김'}
                  </button>
                ))}
              </div>
            </div>
          ) : (
            <div className="absolute inset-0 z-[100] flex flex-col justify-end">
              <div className="absolute inset-0 bg-black/40 backdrop-blur-sm animate-fade-in" onClick={() => setViewingImage(null)} />
              <div className={`${m3.color.surfaceContainerHigh} w-full ${m3.shape.extraLarge} rounded-b-none p-4 pb-10 relative z-50 animate-slide-up`}>
                <div className="w-[32px] h-[4px] bg-slate-400 rounded-full mx-auto mb-6" />
                <div className="px-2 mb-6">
                  <h2 className={`${m3.typography.titleLarge} ${m3.color.onSurface} truncate`}>{viewingImage.name}</h2>
                  <p className={`${m3.typography.bodyMedium} ${m3.color.onSurfaceVariant}`}>이미지가 보호되어 표시되지 않습니다.</p>
                </div>
                <div className="space-y-1">
                  {['pending', 'keep', 'hidden'].map((state) => {
                    if (state === viewingImage.state) return null;
                    const isKeep = state === 'keep';
                    return (
                      <button
                        key={state}
                        onClick={() => handleSingleStateChange(viewingImage, state)}
                        className={`w-full flex items-center px-4 h-[56px] ${m3.shape.medium} hover:bg-black/5 transition-colors`}
                      >
                        <div className={`flex items-center justify-center w-[40px] h-[40px] rounded-full mr-4 ${state === 'pending' ? m3.color.pendingContainer + ' text-amber-600' : state === 'keep' ? m3.color.keepContainer + ' text-emerald-600' : m3.color.hiddenContainer + ' text-slate-500'}`}>
                           {state === 'pending' ? <Clock size={24}/> : state === 'keep' ? <CheckCircle2 size={24}/> : <EyeOff size={24}/>}
                        </div>
                        <span className={`${m3.typography.bodyLarge} ${m3.color.onSurface} flex-1 text-left`}>
                          {state === 'pending' ? '미처리' : state === 'keep' ? '유지' : '숨김'} 상태로 변경
                          {isKeep && <span className="ml-2 text-[12px] text-emerald-700 bg-emerald-100 px-2 py-0.5 rounded-full">이미지 표시됨</span>}
                        </span>
                      </button>
                    );
                  })}
                </div>
              </div>
            </div>
          )
        )}

        {/* 5. 폴더 관리 다이얼로그 플로우 (단일 다이얼로그 상태로 화면 전환 UX 구현) */}
        {dialog.type === 'MANAGER' && (
          <div className="absolute inset-0 z-[60] flex items-center justify-center p-4">
            <div className="absolute inset-0 bg-black/40 animate-fade-in" onClick={closeDialog} />
            <div className={`${m3.color.surfaceContainerHigh} w-full max-w-[320px] ${m3.shape.extraLarge} p-6 relative z-50 animate-scale-in flex flex-col max-h-[90%]`}>
              <h2 className={`${m3.typography.titleLarge} ${m3.color.onSurface} mb-4`}>폴더 관리</h2>
              <div className="flex-1 overflow-y-auto -mx-2 px-2 space-y-1 mb-4">
                {directories.length === 0 && <p className={`${m3.typography.bodyMedium} ${m3.color.onSurfaceVariant} text-center py-4`}>관리 중인 폴더가 없습니다.</p>}
                {directories.map((dir, idx) => (
                  <div key={idx} className={`h-[56px] px-3 ${m3.shape.medium} flex items-center gap-3 transition-colors ${currentDirectory === dir ? m3.color.surface : 'hover:bg-black/5'}`}>
                    <div className="flex-1 flex items-center gap-3 min-w-0 cursor-pointer" onClick={() => { setCurrentDirectory(dir); closeDialog(); }}>
                      <FolderOpen size={24} className={currentDirectory === dir ? m3.color.primary : m3.color.onSurfaceVariant} />
                      <span className={`${m3.typography.bodyLarge} truncate ${currentDirectory === dir ? m3.color.primary : m3.color.onSurface}`}>{dir.split('/').pop()}</span>
                    </div>
                    <button onClick={(e) => { e.stopPropagation(); setDialog({ type: 'DELETE', payload: dir }); }} className="p-2 rounded-full hover:bg-red-100 text-slate-400 hover:text-red-600 transition-colors">
                      <Trash2 size={20} />
                    </button>
                  </div>
                ))}
              </div>
              <div className="flex justify-between items-center border-t border-slate-300 pt-4">
                <button onClick={() => setDialog({ type: 'ADD', payload: null })} className={`flex items-center gap-2 px-4 h-[40px] ${m3.color.primaryContainer} ${m3.color.onPrimaryContainer} ${m3.typography.labelLarge} rounded-full hover:bg-indigo-200 transition-colors`}>
                  <Plus size={18} /> 폴더 추가
                </button>
                <button onClick={closeDialog} className={`h-[40px] px-4 ${m3.typography.labelLarge} ${m3.color.primary} hover:bg-indigo-100 rounded-full transition-colors`}>닫기</button>
              </div>
            </div>
          </div>
        )}

        {dialog.type === 'ADD' && (
          <div className="absolute inset-0 z-[60] flex items-center justify-center p-4">
            <div className="absolute inset-0 bg-black/40 animate-fade-in" onClick={closeDialog} />
            <div className={`${m3.color.surface} w-full max-w-[320px] ${m3.shape.extraLarge} p-6 relative z-50 animate-scale-in`}>
              <div className="flex items-center gap-2 mb-2">
                <button onClick={() => setDialog({ type: 'MANAGER', payload: null })} className="p-1 -ml-2 rounded-full hover:bg-black/5 text-slate-600"><ArrowLeft size={20}/></button>
                <h2 className={`${m3.typography.titleLarge} ${m3.color.onSurface}`}>추가할 폴더 선택</h2>
              </div>
              <div className="space-y-1 max-h-[240px] overflow-y-auto -mx-2 px-2 mt-4">
                {mockAvailableFolders.filter(f => !directories.includes(f.path)).map((folderObj, idx) => (
                  <button key={idx} onClick={() => handleSelectFolderToAdd(folderObj)} className={`w-full h-[56px] px-3 ${m3.shape.medium} flex items-center gap-3 hover:${m3.color.surfaceContainerHigh} transition-colors text-left`}>
                    <div className="p-2 bg-indigo-50 rounded-full"><FolderPlus size={20} className="text-indigo-600" /></div>
                    <div className="flex-1 min-w-0">
                      <p className={`${m3.typography.bodyLarge} ${m3.color.onSurface} truncate`}>{folderObj.path.split('/').pop()}</p>
                    </div>
                  </button>
                ))}
              </div>
            </div>
          </div>
        )}

        {dialog.type === 'RESTORE' && (
          <div className="absolute inset-0 z-[60] flex items-center justify-center p-4">
            <div className="absolute inset-0 bg-black/40 animate-fade-in" onClick={closeDialog} />
            <div className={`${m3.color.surfaceContainerHigh} w-full max-w-[320px] ${m3.shape.extraLarge} p-6 relative z-50 animate-scale-in`}>
              <div className="w-[48px] h-[48px] bg-indigo-100 rounded-full flex items-center justify-center mb-4 text-indigo-600"><RotateCcw size={24} /></div>
              <h2 className={`${m3.typography.titleLarge} ${m3.color.onSurface} mb-4`}>과거 설정 불러오기</h2>
              <p className={`${m3.typography.bodyMedium} ${m3.color.onSurfaceVariant} mb-6`}>이전에 관리했던 기록이 있는 폴더입니다. 당시의 숨김 및 유지 설정을 그대로 적용할까요?</p>
              <div className="flex flex-col gap-2">
                <button onClick={() => confirmAddFolder(dialog.payload.path, true)} className={`h-[40px] px-4 ${m3.color.primaryBg} ${m3.color.onPrimary} ${m3.typography.labelLarge} rounded-full hover:bg-indigo-700 transition-colors`}>설정 복구 및 추가</button>
                <div className="flex gap-2">
                    <button onClick={() => setDialog({ type: 'ADD', payload: null })} className={`flex-1 h-[40px] px-4 ${m3.typography.labelLarge} ${m3.color.onSurfaceVariant} hover:bg-slate-200 rounded-full transition-colors`}>이전</button>
                    <button onClick={() => confirmAddFolder(dialog.payload.path, false)} className={`flex-1 h-[40px] px-4 ${m3.typography.labelLarge} ${m3.color.primary} hover:bg-indigo-100 rounded-full transition-colors`}>새로 시작</button>
                </div>
              </div>
            </div>
          </div>
        )}

        {dialog.type === 'DELETE' && (
          <div className="absolute inset-0 z-[60] flex items-center justify-center p-4">
            <div className="absolute inset-0 bg-black/40 animate-fade-in" onClick={closeDialog} />
            <div className={`${m3.color.surfaceContainerHigh} w-full max-w-[320px] ${m3.shape.extraLarge} p-6 relative z-50 animate-scale-in`}>
              <div className={`w-[48px] h-[48px] bg-red-100 rounded-full flex items-center justify-center mb-4 text-red-600`}><Trash2 size={24} /></div>
              <h2 className={`${m3.typography.titleLarge} ${m3.color.onSurface} mb-4`}>폴더 관리 해제</h2>
              <p className={`${m3.typography.bodyMedium} ${m3.color.onSurfaceVariant} mb-6`}>관리 목록에서 제거합니다. 숨겨둔 파일들의 숨김 상태를 모두 원상 복구(해제) 하시겠습니까?</p>
              <div className="flex flex-col gap-2">
                <button onClick={() => confirmDeleteFolder(dialog.payload, true)} className={`h-[40px] px-4 bg-red-600 text-white ${m3.typography.labelLarge} rounded-full hover:bg-red-700 transition-colors`}>해제 후 삭제 (권장)</button>
                <button onClick={() => confirmDeleteFolder(dialog.payload, false)} className={`h-[40px] px-4 ${m3.color.primaryContainer} ${m3.color.onPrimaryContainer} ${m3.typography.labelLarge} rounded-full hover:bg-indigo-200 transition-colors`}>숨김 유지하고 삭제</button>
                <button onClick={() => setDialog({ type: 'MANAGER', payload: null })} className={`h-[40px] mt-1 px-4 ${m3.typography.labelLarge} ${m3.color.onSurfaceVariant} hover:bg-slate-200 rounded-full transition-colors`}>취소</button>
              </div>
            </div>
          </div>
        )}

        {/* M3 Snackbar */}
        <div className={`absolute bottom-4 left-4 right-4 z-[200] transition-all duration-300 ${snackbar.show ? 'translate-y-0' : 'translate-y-20 opacity-0'}`}>
          <div className="bg-slate-800 text-slate-50 px-4 py-3 rounded-md shadow-lg flex justify-between">
            <span>{snackbar.message}</span>
            <button onClick={() => setSnackbar({ ...snackbar, show: false })} className="text-indigo-300 font-bold ml-4">확인</button>
          </div>
        </div>

      </div>
      <style>{`.animate-fade-in { animation: fadeIn 0.2s ease-out; } @keyframes fadeIn { from { opacity: 0; } to { opacity: 1; } } .animate-slide-up { animation: slideUp 0.3s cubic-bezier(0.2, 0, 0, 1); } @keyframes slideUp { from { transform: translateY(100%); } to { transform: translateY(0); } } .animate-scale-in { animation: scaleIn 0.2s cubic-bezier(0.2, 0, 0, 1); } @keyframes scaleIn { from { transform: scale(0.95); opacity: 0; } to { transform: scale(1); opacity: 1; } }`}</style>
    </div>
  );
}
