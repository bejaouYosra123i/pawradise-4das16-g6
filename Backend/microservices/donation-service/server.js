require('dotenv').config();
const express = require('express');
const mongoose = require('mongoose');
const cors = require('cors');
const { registerWithEureka } = require('./eureka');
const { startRabbitMQ } = require('./rabbitmq');
const { seedAdoptionResource } = require('./utils/seed');
const registerRoutes = require('./routes');
const registerDocs = require('./docs');
const errorHandler = require('./middleware/errorHandler');
const problemDetails = require('./middleware/problemDetails');
const { keycloakAuth } = require('./middleware/auth');
const { hideDonorContacts } = require('./middleware/privacy');
const { metricsMiddleware, registerMetrics } = require('./utils/metrics');

const app = express();
app.use(cors());
app.use(express.json());
app.use(metricsMiddleware);
app.use(problemDetails);
app.use(keycloakAuth());
app.use(hideDonorContacts);

app.get('/health', (req, res) => {
  res.json({
    status: 'UP',
    service: 'donation-service',
    mongo: mongoose.connection.readyState === 1 ? 'connected' : 'disconnected'
  });
});

registerMetrics(app);
registerRoutes(app);
registerDocs(app);
app.use(errorHandler);

const PORT = process.env.PORT || 8086;

mongoose.connect(process.env.MONGO_URI)
  .then(() => {
    console.log('MongoDB connecté');
    seedAdoptionResource().catch((err) => console.error('Ressource adoption non créée :', err.message));
    app.listen(PORT, () => {
      console.log(`donation-service démarré sur le port ${PORT}`);
      registerWithEureka(PORT);
      startRabbitMQ();
    });
  })
  .catch((err) => {
    console.error('Erreur MongoDB :', err.message);
    process.exit(1);
  });