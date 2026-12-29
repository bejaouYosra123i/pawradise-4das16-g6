// Garde l'en-tête Authorization de la requête en cours, pour le transmettre aux appels sortants.
const { AsyncLocalStorage } = require('node:async_hooks');

module.exports = new AsyncLocalStorage();
