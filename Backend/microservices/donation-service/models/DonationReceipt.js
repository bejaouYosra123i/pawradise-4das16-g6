const mongoose = require('mongoose');

const schema = new mongoose.Schema({
  donationId: { type: mongoose.Schema.Types.ObjectId, ref: 'Donation', unique: true, sparse: true },
  orderId: { type: String, unique: true, sparse: true },
  campaignId: { type: String },
  type: { type: String, enum: ['DONATION', 'CAMPAIGN_ORDER'], default: 'DONATION' },
  receiptNumber: { type: String, required: true, unique: true },
  amount: { type: Number, required: true, min: 0 },
  currency: { type: String, default: 'TND' },
  issuedAt: { type: Date, default: Date.now },
  pdfUrl: { type: String },
}, { timestamps: true });

module.exports = mongoose.model('DonationReceipt', schema);
