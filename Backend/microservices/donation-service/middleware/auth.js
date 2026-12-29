// Vérifie le jeton Keycloak et applique les rôles.
const { createRemoteJWKSet, jwtVerify } = require('jose');
const requestContext = require('../utils/requestContext');

const PUBLIC_PATHS = new Set(['/health', '/metrics', '/v3/api-docs']);

// Appels internes d'autres microservices, sans jeton, sur le réseau Docker.
// Depuis l'extérieur, la Gateway exige toujours un jeton.
const INTERNAL_ROUTES = [
  ['GET', /^\/api\/donations\/campaigns$/],                      // VetCare
  ['POST', /^\/api\/donations\/campaigns\/[^/]+\/(spend|refund)$/], // Marketplace
  ['GET', /^\/api\/resources(\/inventory|\/requests)?$/],        // Animal Rescue
  ['POST', /^\/api\/resources\/requests$/],                      // Animal Rescue, Adoption
];

// Écritures ouvertes aux utilisateurs ; toutes les autres sont réservées à ADMIN.
const USER_WRITES = /^\/api\/(donations|donations\/donors|donations\/sponsorships|resources\/requests)$/;

function createAuth({ issuer, keys }) {
  return async function auth(req, res, next) {
    const path = req.path.replace(/(.)\/+$/, '$1');
    if (req.method === 'OPTIONS' || PUBLIC_PATHS.has(path)) return next();

    const header = req.get('authorization');
    if (!header) {
      if (INTERNAL_ROUTES.some(([method, route]) => method === req.method && route.test(path))) return next();
      res.set('WWW-Authenticate', 'Bearer');
      return res.status(401).json({ message: 'Un jeton d\'accès valide est requis' });
    }

    let payload;
    try {
      const [scheme, token] = header.split(' ');
      if (scheme.toLowerCase() !== 'bearer') throw new Error('schéma non supporté');
      ({ payload } = await jwtVerify(token, keys, { issuer, algorithms: ['RS256'] }));
    } catch {
      res.set('WWW-Authenticate', 'Bearer');
      return res.status(401).json({ message: 'Jeton invalide ou expiré' });
    }

    const roles = payload.realm_access?.roles ?? [];
    const isRead = req.method === 'GET' || req.method === 'HEAD';
    const userWrite = req.method === 'POST' && USER_WRITES.test(path) && roles.includes('USER');
    if (!isRead && !userWrite && !roles.includes('ADMIN') && !roles.includes('DONATION_ADMIN')) {
      return res.status(403).json({ message: 'Votre rôle ne permet pas cette action' });
    }

    req.user = { sub: payload.sub, email: payload.email, roles };
    requestContext.run({ authorization: header }, next);
  };
}

function keycloakAuth(env = process.env) {
  const issuer = env.KEYCLOAK_ISSUER_URI || 'http://localhost:8180/realms/pawradise';
  const jwks = env.KEYCLOAK_JWK_SET_URI || `${issuer}/protocol/openid-connect/certs`;
  return createAuth({ issuer, keys: createRemoteJWKSet(new URL(jwks)) });
}

module.exports = { createAuth, keycloakAuth };
