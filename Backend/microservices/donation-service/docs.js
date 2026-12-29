// OpenAPI 3 specification for donation-service (served at /v3/api-docs, aggregated by API Gateway).
// Covers all CRUD routes from routes/index.js plus custom sponsorship, receipt, and campaign report endpoints.

const toSchema = require('./utils/openapiSchema');
const FundraisingCampaign = require('./models/FundraisingCampaign');
const Donor = require('./models/Donor');
const Sponsorship = require('./models/Sponsorship');
const DonationReceipt = require('./models/DonationReceipt');
const Donation = require('./models/Donation');
const ResourceCategory = require('./models/ResourceCategory');
const ResourceInventory = require('./models/ResourceInventory');
const ResourceRequest = require('./models/ResourceRequest');
const ResourceAllocation = require('./models/ResourceAllocation');
const Distribution = require('./models/Distribution');
const Resource = require('./models/Resource');

const resources = [
  // --- Donations ---
  { path: '/api/donations/campaigns',    tag: 'Fundraising Campaigns', filters: ['status', 'shelterId'], model: FundraisingCampaign },
  { path: '/api/donations/donors',       tag: 'Donors',                filters: ['userId', 'email'], model: Donor },
  { path: '/api/donations/sponsorships', tag: 'Sponsorships',          filters: ['donorId', 'targetType', 'status', 'animalId', 'shelterId'], model: Sponsorship },
  { path: '/api/donations/receipts',     tag: 'Donation Receipts',     filters: ['donationId'], model: DonationReceipt },
  { path: '/api/donations',              tag: 'Donations',             filters: ['donorId', 'campaignId', 'paymentStatus', 'frequency'], model: Donation, omitOnCreate: ['paymentStatus'] },
  // --- Resources ---
  { path: '/api/resources/categories',    tag: 'Resource Categories',  filters: [], model: ResourceCategory },
  { path: '/api/resources/inventory',     tag: 'Resource Inventory',   filters: ['resourceId'], model: ResourceInventory },
  { path: '/api/resources/requests',      tag: 'Resource Requests',    filters: ['status', 'requesterId', 'requesterType', 'priority', 'rescueMissionId'], model: ResourceRequest, omitOnCreate: ['status', 'decision.decidedBy', 'decision.decidedAt', 'decision.reason'] },
  { path: '/api/resources/allocations',   tag: 'Resource Allocations', filters: ['requestId', 'status'], model: ResourceAllocation },
  { path: '/api/resources/distributions', tag: 'Distributions',        filters: ['allocationId', 'status'], model: Distribution },
  { path: '/api/resources',               tag: 'Resources',            filters: ['categoryId', 'active'], model: Resource },
];

const bearerSecurity = [{ bearerAuth: [] }];

function crudPaths({ path, tag, filters, model, omitOnCreate = [] }) {
  const ok = (d) => ({ description: d });
  const json = (schema) => ({ 'application/json': { schema } });
  const createBody = { required: true, content: json(toSchema(model.schema, omitOnCreate)) };
  const body = { required: true, content: json(toSchema(model.schema)) };
  const id = [{ name: 'id', in: 'path', required: true, schema: { type: 'string' }, description: 'MongoDB ObjectId' }];
  const query = filters.map((f) => ({ name: f, in: 'query', required: false, schema: { type: 'string' } }));
  return {
    [path]: {
      get:  { tags: [tag], summary: `List (${tag})`, security: bearerSecurity, parameters: query, responses: { 200: ok('OK'), 401: ok('Missing or invalid JWT') } },
      post: { tags: [tag], summary: `Create (${tag})`, security: bearerSecurity, requestBody: createBody, responses: { 201: ok('Created'), 400: ok('Validation error'), 401: ok('Missing or invalid JWT'), 409: ok('Conflict / Duplicate') } },
    },
    [`${path}/{id}`]: {
      get:    { tags: [tag], summary: `Get by id (${tag})`, security: bearerSecurity, parameters: id, responses: { 200: ok('OK'), 401: ok('Missing or invalid JWT'), 404: ok('Not found') } },
      put:    { tags: [tag], summary: `Update (${tag})`, security: bearerSecurity, parameters: id, requestBody: body, responses: { 200: ok('Updated'), 400: ok('Validation error'), 401: ok('Missing or invalid JWT'), 404: ok('Not found') } },
      delete: { tags: [tag], summary: `Delete (${tag})`, security: bearerSecurity, parameters: id, responses: { 204: ok('Deleted'), 401: ok('Missing or invalid JWT'), 404: ok('Not found') } },
    },
  };
}

function withSecurityResponses(paths) {
    for (const [path, operations] of Object.entries(paths)) {
        for (const [method, operation] of Object.entries(operations)) {
            if (path === '/health') { operation.security = []; continue; }
            operation.responses[401] = { description: 'Jeton absent ou invalide' };
            if (method !== 'get') operation.responses[403] = { description: 'Rôle insuffisant' };
        }
    }
    return paths;
}

module.exports = function registerDocs(app) {
  app.get('/v3/api-docs', (req, res) => {
    const idParam = [{ name: 'id', in: 'path', required: true, schema: { type: 'string' }, description: 'MongoDB ObjectId' }];
    const amountBody = {
      required: true,
      content: {
        'application/json': {
          schema: {
            type: 'object',
            properties: { amount: { type: 'number', minimum: 0.01, example: 100 } },
            required: ['amount'],
          },
        },
      },
    };

    res.json({
      openapi: '3.0.3',
      info: {
        title: 'PAWRADISE - Donation & Resource Management Service (Shared)',
        version: '1.0.0',
        description: 'Shared polyglot microservice (Node.js + Express 5 + MongoDB + RabbitMQ), registered in Eureka (multi-server) and routed via API Gateway (:8888). Supports fundraising campaigns, donors, donations, sponsorships, receipts, and shared shelter/rescue resource inventory.',
      },
      servers: [{ url: 'http://localhost:8888/donation', description: 'API Gateway' }],
      components: {
        securitySchemes: {
          bearerAuth: {
            type: 'http',
            scheme: 'bearer',
            bearerFormat: 'JWT',
            description: 'Keycloak access token issued by http://localhost:8180/realms/pawradise',
          },
        },
      },
      security: bearerSecurity,
      paths: withSecurityResponses(Object.assign(
        {
          '/health': {
            get: { tags: ['Monitoring'], summary: 'Service & MongoDB health check', responses: { 200: { description: 'UP' } } },
          },
          '/api/donations/campaigns/{id}/spend': {
            post: {
              tags: ['Fundraising Campaigns'],
              summary: 'Atomically debit remaining budget of an ACTIVE campaign (called by marketplace-service)',
              security: bearerSecurity,
              parameters: idParam,
              requestBody: amountBody,
              responses: { 200: { description: 'Budget debited' }, 400: { description: 'Invalid amount' }, 401: { description: 'Missing or invalid JWT' }, 404: { description: 'Campaign not found' }, 409: { description: 'Inactive, expired, or insufficient budget' } },
            },
          },
          '/api/donations/campaigns/{id}/refund': {
            post: {
              tags: ['Fundraising Campaigns'],
              summary: 'Refund spent budget of a campaign (compensation)',
              security: bearerSecurity,
              parameters: idParam,
              requestBody: amountBody,
              responses: { 200: { description: 'Budget refunded' }, 400: { description: 'Invalid amount' }, 401: { description: 'Missing or invalid JWT' }, 404: { description: 'Campaign not found' }, 409: { description: 'Amount exceeds spentAmount' } },
            },
          },
          '/api/donations/campaigns/{id}/report': {
            get: {
              tags: ['Fundraising Campaigns'],
              summary: 'Consolidated report (Campaign + Donations/Receipts + Marketplace Orders + Animal Rescue Missions)',
              security: bearerSecurity,
              parameters: idParam,
              responses: { 200: { description: 'Report generated (partial degradation if a sibling service is unavailable)' }, 401: { description: 'Missing or invalid JWT' }, 404: { description: 'Campaign not found' } },
            },
          },
          '/api/donations/sponsorships/summary': {
            get: {
              tags: ['Sponsorships'],
              summary: 'Aggregated sponsorship statistics (counts by status/target, active committed amount)',
              security: bearerSecurity,
              responses: { 200: { description: 'Summary returned' }, 401: { description: 'Missing or invalid JWT' } },
            },
          },
          '/api/donations/sponsorships/{id}/pause': {
            put: {
              tags: ['Sponsorships'],
              summary: 'Pause an ACTIVE sponsorship',
              security: bearerSecurity,
              parameters: idParam,
              responses: { 200: { description: 'Sponsorship paused' }, 404: { description: 'Not found' }, 409: { description: 'Invalid state transition' } },
            },
          },
          '/api/donations/sponsorships/{id}/resume': {
            put: {
              tags: ['Sponsorships'],
              summary: 'Resume a PAUSED sponsorship',
              security: bearerSecurity,
              parameters: idParam,
              responses: { 200: { description: 'Sponsorship resumed' }, 404: { description: 'Not found' }, 409: { description: 'Invalid state transition' } },
            },
          },
          '/api/donations/sponsorships/{id}/end': {
            put: {
              tags: ['Sponsorships'],
              summary: 'End an ACTIVE or PAUSED sponsorship',
              security: bearerSecurity,
              parameters: idParam,
              responses: { 200: { description: 'Sponsorship ended' }, 404: { description: 'Not found' }, 409: { description: 'Invalid state transition' } },
            },
          },
          '/api/donations/receipts/generate/{donationId}': {
            post: {
              tags: ['Donation Receipts'],
              summary: 'Idempotently generate a receipt for a COMPLETED donation',
              security: bearerSecurity,
              parameters: [{ name: 'donationId', in: 'path', required: true, schema: { type: 'string' }, description: 'Donation ObjectId' }],
              responses: { 200: { description: 'Existing receipt returned' }, 201: { description: 'Receipt created' }, 404: { description: 'Donation not found' }, 409: { description: 'Donation payment is not COMPLETED' } },
            },
          },
          '/api/donations/receipts/number/{receiptNumber}': {
            get: {
              tags: ['Donation Receipts'],
              summary: 'Find a receipt by its unique receiptNumber',
              security: bearerSecurity,
              parameters: [{ name: 'receiptNumber', in: 'path', required: true, schema: { type: 'string' }, example: 'REC-DON-ABC123-4567' }],
              responses: { 200: { description: 'Receipt found' }, 404: { description: 'Receipt not found' } },
            },
          },
        },
        ...resources.map(crudPaths),
      )),
    });
  });
};
