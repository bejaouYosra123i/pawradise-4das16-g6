const previews = new Map<string, string>();

export function rememberPhotoPreview(url: string, file: File) {
  const previous = previews.get(url);
  if (previous) URL.revokeObjectURL(previous);
  previews.set(url, URL.createObjectURL(file));
  if (previews.size > 20) {
    const oldest = previews.keys().next().value;
    if (oldest) {
      URL.revokeObjectURL(previews.get(oldest)!);
      previews.delete(oldest);
    }
  }
}

export function photoPreview(url: string) {
  return previews.get(url) || url;
}
