// Transforme toute réponse d'erreur en Problem Details (RFC 9457).
const { STATUS_CODES } = require('node:http');

module.exports = (req, res, next) => {
  const json = res.json.bind(res);
  res.json = (body) => {
    const status = res.statusCode;
    if (status < 400) return json(body);
    const { message, detail, ...extra } = body || {};
    res.type('application/problem+json');
    return json({
      type: 'about:blank',
      title: STATUS_CODES[status],
      status,
      detail: message || detail || STATUS_CODES[status],
      ...extra,
      ...(message && detail ? { cause: detail } : {}),
    });
  };
  next();
};
