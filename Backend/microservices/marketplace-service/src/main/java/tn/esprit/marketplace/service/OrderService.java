package tn.esprit.marketplace.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.marketplace.client.AdoptionClient;
import tn.esprit.marketplace.client.AnimalRescueClient;
import tn.esprit.marketplace.client.DonationClient;
import tn.esprit.marketplace.dto.AdoptionKitOrderRequest;
import tn.esprit.marketplace.dto.CampaignOrderRequest;
import tn.esprit.marketplace.dto.CheckoutRequest;
import tn.esprit.marketplace.dto.OrderLineRequest;
import tn.esprit.marketplace.dto.OrderRequest;
import tn.esprit.marketplace.dto.OrderResponse;
import tn.esprit.marketplace.dto.RescueSuppliesOrderRequest;
import tn.esprit.marketplace.entity.Cart;
import tn.esprit.marketplace.entity.CartItem;
import tn.esprit.marketplace.entity.Delivery;
import tn.esprit.marketplace.entity.Order;
import tn.esprit.marketplace.entity.OrderItem;
import tn.esprit.marketplace.entity.Payment;
import tn.esprit.marketplace.entity.Product;
import tn.esprit.marketplace.entity.enums.CartStatus;
import tn.esprit.marketplace.entity.enums.DeliveryPriority;
import tn.esprit.marketplace.entity.enums.OrderStatus;
import tn.esprit.marketplace.entity.enums.OrderType;
import tn.esprit.marketplace.entity.enums.PaymentMethod;
import tn.esprit.marketplace.entity.enums.PaymentStatus;
import tn.esprit.marketplace.exception.ResourceNotFoundException;
import tn.esprit.marketplace.mapper.OrderMapper;
import tn.esprit.marketplace.messaging.MarketplaceEventPublisher;
import tn.esprit.marketplace.messaging.StockLowEvent;
import tn.esprit.marketplace.repository.CartRepository;
import tn.esprit.marketplace.repository.OrderRepository;
import tn.esprit.marketplace.repository.ProductRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import tn.esprit.marketplace.entity.enums.SellerStatus;

@Service
@RequiredArgsConstructor
@Transactional
public class OrderService {

    private static final BigDecimal DEFAULT_KIT_BUDGET = new BigDecimal("150.00");
    private static final BigDecimal KIT_DISCOUNT_RATE = new BigDecimal("0.10");
    private static final int MAX_KIT_ITEMS = 3;

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final OrderMapper mapper;
    private final AdoptionClient adoptionClient;
    private final DonationClient donationClient;
    private final AnimalRescueClient animalRescueClient;
    private final MarketplaceEventPublisher eventPublisher;
    private final SellerService sellerService;

    // Panier -> commande
    public OrderResponse checkout(String userId, CheckoutRequest request) {
        Cart cart = cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE)
                .orElseThrow(() -> new IllegalStateException("Aucun panier actif pour cet utilisateur"));
        if (cart.getItems().isEmpty()) {
            throw new IllegalStateException("Le panier est vide");
        }
        Order order = newOrder(userId, request.shippingAddress());
        for (CartItem item : cart.getItems()) {
            addLine(order, item.getProduct(), item.getQuantity());
        }
        cart.setStatus(CartStatus.CHECKED_OUT);
        return mapper.toResponse(saveWithPayment(order, request.paymentMethod()));
    }

    // Commande directe sans panier (utilisee par le service Donation)
    public OrderResponse createDirect(OrderRequest request) {
        Order order = newOrder(request.userId(), request.shippingAddress());
        for (OrderLineRequest line : request.items()) {
            Product product = productRepository.findById(line.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("Produit", line.productId()));
            addLine(order, product, line.quantity());
        }
        return mapper.toResponse(saveWithPayment(order, request.paymentMethod()));
    }

    // S1 (Marketplace <-> Adoption) : kit de bienvenue post-adoption avec remise 10%, plafond et anti-doublon
    public OrderResponse createAdoptionKitOrder(AdoptionKitOrderRequest request) {
        AdoptionClient.CandidatureDto candidature = adoptionClient.getCandidature(request.candidatureId());
        if (!"APPROUVEE".equalsIgnoreCase(candidature.statut())) {
            throw new IllegalStateException("La candidature " + request.candidatureId()
                    + " n'est pas approuvee (statut : " + candidature.statut() + ")");
        }
        if (candidature.idCandidat() == null
                || !candidature.idCandidat().equals(request.userId())) {
            throw new IllegalStateException("L'utilisateur " + request.userId()
                    + " ne correspond pas au candidat de cette adoption");
        }
        if (orderRepository.existsByAdoptionIdAndStatusNot(request.candidatureId(), OrderStatus.CANCELLED)) {
            throw new IllegalStateException("Un kit de bienvenue a deja ete commande pour cette adoption");
        }

        BigDecimal budgetCap = (request.maxBudget() != null && request.maxBudget().signum() > 0)
                ? request.maxBudget()
                : DEFAULT_KIT_BUDGET;

        List<Product> candidates = productRepository.findByTargetAnimal(request.targetAnimal()).stream()
                .filter(Product::isAvailable)
                .sorted(Comparator.comparing(Product::getPrice))
                .toList();

        if (candidates.isEmpty()) {
            throw new IllegalStateException("Aucun produit disponible pour l'espece " + request.targetAnimal());
        }

        Order order = newOrder(request.userId(), request.shippingAddress());
        order.setOrderType(OrderType.ADOPTION_KIT);
        order.setAdoptionId(request.candidatureId());

        BigDecimal netTotal = BigDecimal.ZERO;
        int added = 0;
        for (Product product : candidates) {
            if (added >= MAX_KIT_ITEMS) {
                break;
            }
            BigDecimal discountedPrice = product.getPrice()
                    .multiply(BigDecimal.ONE.subtract(KIT_DISCOUNT_RATE))
                    .setScale(2, RoundingMode.HALF_UP);
            if (netTotal.add(discountedPrice).compareTo(budgetCap) <= 0) {
                addLine(order, product, 1);
                netTotal = netTotal.add(discountedPrice);
                added++;
            }
        }

        if (order.getItems().isEmpty()) {
            throw new IllegalStateException("Aucun produit ne rentre dans le plafond budgetaire de " + budgetCap);
        }

        BigDecimal gross = order.getItems().stream()
                .map(OrderItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal discount = gross.multiply(KIT_DISCOUNT_RATE).setScale(2, RoundingMode.HALF_UP);
        order.applyDiscount(discount);

        return mapper.toResponse(saveWithPayment(order, request.paymentMethod()));
    }

    // S2 (Marketplace <-> Donation) : commande financee par campagne avec debit atomique et compensation
    public OrderResponse createCampaignOrder(CampaignOrderRequest request) {
        Order order = newOrder(request.userId(), request.shippingAddress());
        order.setOrderType(OrderType.CAMPAIGN);
        order.setCampaignId(request.campaignId());

        for (OrderLineRequest line : request.items()) {
            Product product = productRepository.findById(line.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("Produit", line.productId()));
            addLine(order, product, line.quantity());
        }

        donationClient.spendCampaignBudget(request.campaignId(), order.getTotalAmount());
        return savePaidOrderWithCampaignCompensation(order, request.campaignId(), DeliveryPriority.NORMAL);
    }

    // M1 (Marketplace <-> Animal Rescue + Donation) : commande prioritaire pour mission de sauvetage
    public OrderResponse createRescueSuppliesOrder(RescueSuppliesOrderRequest request) {
        AnimalRescueClient.RescueMissionDto mission = animalRescueClient.getMission(request.missionId());
        if ("COMPLETED".equalsIgnoreCase(mission.status())) {
            throw new IllegalStateException("La mission " + request.missionId() + " est deja terminee");
        }
        AnimalRescueClient.RescueRequestDto rescueRequest = animalRescueClient.getRequest(mission.requestId());
        boolean isCritical = "CRITICAL".equalsIgnoreCase(rescueRequest.urgencyLevel());

        String address = (request.shippingAddress() != null && !request.shippingAddress().isBlank())
                ? request.shippingAddress()
                : rescueRequest.locationAddress();
        if (address == null || address.isBlank()) {
            throw new IllegalArgumentException("L'adresse de livraison est obligatoire");
        }

        Order order = newOrder(request.userId(), address);
        order.setOrderType(OrderType.RESCUE_SUPPLIES);
        order.setRescueMissionId(request.missionId());
        order.setCampaignId(request.campaignId());

        for (OrderLineRequest line : request.items()) {
            Product product = productRepository.findById(line.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("Produit", line.productId()));
            addLine(order, product, line.quantity());
        }

        donationClient.spendCampaignBudget(request.campaignId(), order.getTotalAmount());
        DeliveryPriority priority = isCritical ? DeliveryPriority.EXPRESS : DeliveryPriority.NORMAL;
        return savePaidOrderWithCampaignCompensation(order, request.campaignId(), priority);
    }

    private OrderResponse savePaidOrderWithCampaignCompensation(Order order, String campaignId, DeliveryPriority priority) {
        try {
            Payment payment = new Payment();
            payment.setOrder(order);
            payment.setMethod(PaymentMethod.CARD_TEST);
            payment.setAmount(order.getTotalAmount());
            payment.process();
            order.setPayment(payment);
            order.confirmPayment();

            Delivery delivery = new Delivery();
            delivery.setOrder(order);
            delivery.setAddress(order.getShippingAddress());
            delivery.setPriority(priority);
            delivery.generateTrackingNumber();
            order.setDelivery(delivery);

            return mapper.toResponse(orderRepository.save(order));
        } catch (RuntimeException e) {
            donationClient.refundCampaignBudget(campaignId, order.getTotalAmount());
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public OrderResponse findById(Long id) {
        return mapper.toResponse(getEntity(id));
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> findByUser(String userId) {
        return orderRepository.findByUserId(userId).stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> findBySeller(Long sellerId) {
        return orderRepository.findDistinctByItemsSellerId(sellerId).stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> findByCampaign(String campaignId) {
        return orderRepository.findByCampaignId(campaignId).stream().map(mapper::toResponse).toList();
    }

    // Annulation : remet le stock et rembourse si deja paye
    public OrderResponse cancel(Long id) {
        Order order = getEntity(id);
        order.cancel();
        for (OrderItem item : order.getItems()) {
            item.getProduct().increaseStock(item.getQuantity());
        }
        Payment payment = order.getPayment();
        boolean wasPaid = payment != null && payment.getStatus() == PaymentStatus.SUCCESS;
        if (payment != null) {
            if (wasPaid) {
                payment.refund();
            } else if (payment.getStatus() == PaymentStatus.PENDING) {
                payment.setStatus(PaymentStatus.FAILED);
            }
        }
        if (wasPaid && (order.getOrderType() == OrderType.CAMPAIGN || order.getOrderType() == OrderType.RESCUE_SUPPLIES)
                && order.getCampaignId() != null) {
            donationClient.refundCampaignBudget(order.getCampaignId(), order.getTotalAmount());
        }
        return mapper.toResponse(order);
    }

    private Order newOrder(String userId, String shippingAddress) {
        Order order = new Order();
        order.setUserId(userId);
        order.setShippingAddress(shippingAddress);
        return order;
    }

    // Le stock baisse en meme temps que la ligne est ajoutee
    private void addLine(Order order, Product product, int quantity) {
        if (product.getSeller().getStatus() != SellerStatus.ACTIVE) {
            throw new IllegalStateException(
                    "La boutique de ce produit n'est pas active");
        }
        product.decreaseStock(quantity);
        order.addItem(product, quantity);
        if (product.isLowStock()) {
            int suggestedQty = Math.max(10, product.getLowStockThreshold() * 3 - product.getStockQuantity());
            try {
                eventPublisher.publishStockLow(new StockLowEvent(
                        product.getId(),
                        product.getName(),
                        product.getSeller().getId(),
                        product.getStockQuantity(),
                        product.getLowStockThreshold(),
                        suggestedQty
                ));
            } catch (Exception e) {
                // Ne bloque pas la commande si RabbitMQ est momentanement indisponible
            }
        }
    }

    private Order saveWithPayment(Order order, PaymentMethod method) {
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setMethod(method);
        payment.setAmount(order.getTotalAmount());
        order.setPayment(payment);
        return orderRepository.save(order);
    }

    private Order getEntity(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Commande", id));
    }
}