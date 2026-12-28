const amqp = require('amqplib');
const ResourceCategory = require('./models/ResourceCategory');
const Resource = require('./models/Resource');
const ResourceInventory = require('./models/ResourceInventory');
const DonationReceipt = require('./models/DonationReceipt');
const Sponsorship = require('./models/Sponsorship');

const EXCHANGE = 'pawradise.events';
const ORDER_DELIVERED_QUEUE = 'donation.order-delivered';
const ADOPTION_COMPLETED_QUEUE = 'donation.adoption-completed';

async function handleOrderDelivered(event) {
  console.log('[RabbitMQ] OrderDelivered reçu :', event);

  // 1. Mise à jour du stock de ressources (ResourceInventory)
  const items = Array.isArray(event.items) ? event.items : [];
  if (items.length > 0) {
    let category = await ResourceCategory.findOne({ name: 'Fournitures Marketplace' });
    if (!category) {
      category = await ResourceCategory.create({
        name: 'Fournitures Marketplace',
        description: 'Ressources issues des commandes livrées depuis Marketplace',
      });
    }

    for (const item of items) {
      const qty = Number(item.quantity) || 0;
      if (qty <= 0 || !item.productName) continue;

      let resource = await Resource.findOne({ name: item.productName });
      if (!resource) {
        resource = await Resource.create({
          name: item.productName,
          categoryId: category._id,
          unit: 'unité',
        });
      }

      await ResourceInventory.findOneAndUpdate(
        { resourceId: resource._id },
        { $inc: { quantity: qty }, $setOnInsert: { location: 'Entrepôt Principal' } },
        { upsert: true, new: true }
      );
    }
  }

  // 2. Génération du reçu (avec idempotence sur orderId)
  if (event.orderId != null) {
    const orderIdStr = String(event.orderId);
    const existing = await DonationReceipt.findOne({ orderId: orderIdStr });
    if (!existing) {
      const receipt = await DonationReceipt.create({
        orderId: orderIdStr,
        campaignId: event.campaignId || undefined,
        type: 'CAMPAIGN_ORDER',
        receiptNumber: `REC-ORD-${orderIdStr}-${Date.now().toString().slice(-4)}`,
        amount: Number(event.totalAmount) || 0,
      });
      console.log(`[RabbitMQ] Reçu généré : ${receipt.receiptNumber}`);
    }
  }
}

async function handleAdoptionCompleted(event, channel) {
  console.log('[RabbitMQ] AdoptionCompleted reçu :', event);
  if (!event.idAnimal) return;

  const activeSponsorships = await Sponsorship.find({
    targetType: 'ANIMAL',
    animalId: String(event.idAnimal),
    status: 'ACTIVE',
  });

  for (const sp of activeSponsorships) {
    sp.status = 'ENDED';
    sp.endDate = new Date();
    await sp.save();

    const endedEvent = {
      sponsorshipId: String(sp._id),
      donorId: String(sp.donorId),
      animalId: sp.animalId,
      endedAt: sp.endDate.toISOString(),
    };
    channel.publish(EXCHANGE, 'sponsorship.ended', Buffer.from(JSON.stringify(endedEvent)), {
      contentType: 'application/json',
      persistent: true,
    });
    console.log('[RabbitMQ] SponsorshipEnded publié :', endedEvent);
  }
}

async function startRabbitMQ() {
  const url = process.env.RABBITMQ_URL || 'amqp://guest:guest@localhost:5672';
  try {
    const conn = await amqp.connect(url);
    conn.on('error', (err) => {
      console.error('[RabbitMQ] Erreur de connexion :', err.message);
    });
    const channel = await conn.createChannel();
    await channel.assertExchange(EXCHANGE, 'topic', { durable: true });

    await channel.assertQueue(ORDER_DELIVERED_QUEUE, { durable: true });
    await channel.bindQueue(ORDER_DELIVERED_QUEUE, EXCHANGE, 'order.delivered');

    await channel.assertQueue(ADOPTION_COMPLETED_QUEUE, { durable: true });
    await channel.bindQueue(ADOPTION_COMPLETED_QUEUE, EXCHANGE, 'adoption.completed');

    channel.consume(ORDER_DELIVERED_QUEUE, async (msg) => {
      if (!msg) return;
      try {
        const event = JSON.parse(msg.content.toString());
        await handleOrderDelivered(event);
        channel.ack(msg);
      } catch (err) {
        console.error('[RabbitMQ] Erreur OrderDelivered :', err.message);
        channel.nack(msg, false, false);
      }
    });

    channel.consume(ADOPTION_COMPLETED_QUEUE, async (msg) => {
      if (!msg) return;
      try {
        const event = JSON.parse(msg.content.toString());
        await handleAdoptionCompleted(event, channel);
        channel.ack(msg);
      } catch (err) {
        console.error('[RabbitMQ] Erreur AdoptionCompleted :', err.message);
        channel.nack(msg, false, false);
      }
    });

    console.log('RabbitMQ connecté (queues donation.order-delivered & donation.adoption-completed)');
  } catch (err) {
    console.error('RabbitMQ indisponible au démarrage :', err.message);
  }
}

module.exports = { startRabbitMQ, handleOrderDelivered, handleAdoptionCompleted };
