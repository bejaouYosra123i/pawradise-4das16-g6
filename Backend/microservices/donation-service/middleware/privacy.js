const Donor = require('../models/Donor');

// Les coordonnées d'un donateur ne sont visibles que par lui-même et les administrateurs.
function redact(value, user) {
  if (Array.isArray(value)) return value.map((v) => redact(v, user));
  if (!value || typeof value !== 'object') return value;
  const out = Object.fromEntries(Object.entries(value).map(([k, v]) => [k, redact(v, user)]));
  const isDonor = 'firstName' in out && 'lastName' in out;
  const own = isDonor && user
    && ((out.userId && out.userId === user.sub) || (out.email && out.email === user.email?.toLowerCase()));
  if (isDonor && !own) {
    delete out.email;
    delete out.phone;
  }
  return out;
}

const isAdmin = (user) => Boolean(user?.roles.some((r) => r === 'ADMIN' || r === 'DONATION_ADMIN'));

// Masque e-mail et téléphone, y compris dans les donateurs imbriqués (populate).
function hideDonorContacts(req, res, next) {
  const json = res.json.bind(res);
  res.json = (body) => {
    if (isAdmin(req.user) || res.statusCode >= 400) return json(body);
    // conversion en JSON simple avant le filtrage (documents Mongoose)
    return json(body === undefined ? body : redact(JSON.parse(JSON.stringify(body)), req.user));
  };
  next();
}

// Une nouvelle demande est toujours PENDING, sauf si un administrateur la crée.
function forcePendingRequest(req, res, next) {
  if (req.method === 'POST' && !isAdmin(req.user) && req.body) {
    delete req.body.status;
    delete req.body.decision;
  }
  next();
}

// Un utilisateur ne crée que son propre profil donateur.
function forceOwnDonorProfile(req, res, next) {
  if (!isAdmin(req.user) && req.user && req.body) req.body.userId = req.user.sub;
  next();
}

// Un don ou un parrainage ne peut pas être fait au nom d'un autre donateur.
async function requireOwnDonor(req, res, next) {
  try {
    const donorId = req.body?.donorId;
    if (isAdmin(req.user) || !donorId) return next();
    const donor = await Donor.findById(donorId);
    if (!donor) return res.status(404).json({ message: 'Donateur introuvable' });
    const own = (donor.userId && donor.userId === req.user?.sub)
      || (donor.email && donor.email === req.user?.email?.toLowerCase());
    if (!own) return res.status(403).json({ message: 'Ce profil donateur ne vous appartient pas' });
    next();
  } catch (e) {
    next(e);
  }
}

module.exports = { hideDonorContacts, forcePendingRequest, forceOwnDonorProfile, requireOwnDonor };
