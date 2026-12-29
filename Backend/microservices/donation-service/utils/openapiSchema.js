// Construit un schéma OpenAPI à partir d'un modèle Mongoose.
const TYPES = {
  String: { type: 'string' },
  Number: { type: 'number' },
  Boolean: { type: 'boolean' },
  Date: { type: 'string', format: 'date-time' },
  ObjectId: { type: 'string', pattern: '^[a-f0-9]{24}$' },
};

function fieldSchema(type) {
  if (type.instance === 'Array') {
    const sub = type.schema || type.caster?.schema;
    return { type: 'array', items: sub ? toSchema(sub) : { type: 'string' } };
  }
  const out = { ...(TYPES[type.instance] || { type: 'object' }) };
  const { enum: values, min, default: def } = type.options;
  if (values) out.enum = values;
  if (min !== undefined) out.minimum = min;
  if (['string', 'number', 'boolean'].includes(typeof def)) out.default = def;
  return out;
}

function toSchema(schema, omit = []) {
  const root = { type: 'object', properties: {} };
  for (const [path, type] of Object.entries(schema.paths)) {
    if (['_id', '__v', 'createdAt', 'updatedAt', ...omit].includes(path)) continue;
    const keys = path.split('.');
    const name = keys.pop();
    let node = root;
    for (const key of keys) {
      node.properties[key] ||= { type: 'object', properties: {} };
      node = node.properties[key];
    }
    node.properties[name] = fieldSchema(type);
    // les champs obligatoires sous condition (fonction) ne sont pas listés
    if (type.options.required === true) (node.required ||= []).push(name);
  }
  return root;
}

module.exports = toSchema;
