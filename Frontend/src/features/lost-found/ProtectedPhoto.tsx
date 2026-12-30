import { useEffect, useState } from 'react';
import { readAccessToken } from '../../auth/keycloak';
import { en } from '../../i18n/en';

export default function ProtectedPhoto({ url }: { url: string }) {
  const path = url.startsWith('/lost-found/') ? '/api' + url : url;
  const protectedPath = path.startsWith('/api/lost-found/api/uploads/');
  const [source, setSource] = useState('');
  useEffect(() => {
    if (!protectedPath) return;
    let active = true;
    let objectUrl = '';
    void readAccessToken().then(async token => {
      if (!token || !active) return;
      const response = await fetch(path, { headers: { Authorization: `Bearer ${token}` } });
      if (!response.ok || !active) return;
      const blob = await response.blob();
      if (!active) return;
      objectUrl = URL.createObjectURL(blob);
      setSource(objectUrl);
    }).catch(() => undefined);
    return () => { active = false; if (objectUrl) URL.revokeObjectURL(objectUrl); };
  }, [path, protectedPath]);
  const src = protectedPath ? source : path;
  return src ? <img className="related-photo" src={src} alt={en.photo.previewAlt} /> : null;
}
