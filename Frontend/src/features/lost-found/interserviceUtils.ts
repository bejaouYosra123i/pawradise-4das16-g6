import { createElement } from 'react';

export const featureChip = (name: string) => createElement('span', { className: 'service-chip', key: name }, name);
