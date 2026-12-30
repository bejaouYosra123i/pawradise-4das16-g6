import { useRef, useState } from 'react';
import { photoPreview, rememberPhotoPreview } from './photoPreviews';
import { uploadLostFoundPhoto } from '../../api/lostFound';
import { en } from '../../i18n/en';

async function resized(file: File): Promise<File> {
  const source = URL.createObjectURL(file);
  try {
    const image = new Image(); image.src = source; await image.decode();
    const ratio = Math.min(1, 1600 / Math.max(image.width, image.height));
    const canvas = document.createElement('canvas'); canvas.width = Math.round(image.width * ratio); canvas.height = Math.round(image.height * ratio);
    canvas.getContext('2d')!.drawImage(image, 0, 0, canvas.width, canvas.height);
    const blob = await new Promise<Blob>((resolve, reject) => canvas.toBlob(b => b ? resolve(b) : reject(new Error(en.photo.resizeError)), file.type, .86));
    return new File([blob], file.name.replace(/\.[^.]+$/, '') + (file.type === 'image/png' ? '.png' : file.type === 'image/webp' ? '.webp' : '.jpg'), { type: file.type });
  } finally { URL.revokeObjectURL(source); }
}
export default function PhotoUpload({ value, onChange, privateEvidence = false }: { value: string; onChange: (url: string) => void; privateEvidence?: boolean }) {
  const input = useRef<HTMLInputElement>(null), [busy, setBusy] = useState(false), [error, setError] = useState('');
  async function choose(file?: File) {
    if (!file) return;
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) { setError(en.photo.typeError); return; }
    if (file.size > 5 * 1024 * 1024) { setError(en.photo.sizeError); return; }
    setError(''); setBusy(true);
    try {
      const url = await uploadLostFoundPhoto(await resized(file), privateEvidence);
      rememberPhotoPreview(url, file);
      onChange(url);
    } catch { setError(en.photo.uploadError); } finally { setBusy(false); }
  }
  return <div className="photo-upload" onDragOver={e => e.preventDefault()} onDrop={e => { e.preventDefault(); void choose(e.dataTransfer.files[0]); }}>
    {value ? <div className="photo-preview"><img src={photoPreview(value)} alt={en.photo.previewAlt} /><button type="button" className="btn secondary" onClick={() => onChange('')}>{en.photo.remove}</button></div> : <div className="drop-zone"><span aria-hidden="true">▧</span><strong>{busy ? en.photo.uploading : en.photo.drop}</strong><button type="button" className="btn secondary" disabled={busy} onClick={() => input.current?.click()}>{en.photo.choose}</button><small>{en.photo.help}</small></div>}
    <input ref={input} className="visually-hidden" type="file" accept="image/jpeg,image/png,image/webp" aria-label={en.photo.choose} onChange={e => void choose(e.target.files?.[0])} />
    {error && <p role="alert" className="field-error">{error}</p>}
  </div>;
}
