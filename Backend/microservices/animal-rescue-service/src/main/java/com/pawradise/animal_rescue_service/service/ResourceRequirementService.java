package com.pawradise.animal_rescue_service.service;

import com.pawradise.animal_rescue_service.client.DonationClient;
import com.pawradise.animal_rescue_service.client.MarketplaceClient;
import com.pawradise.animal_rescue_service.client.dto.DonationInventoryItemDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationPageResponseDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationRequestItemDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationResourceDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationResourceRequestCreateDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationResourceRequestResponseDTO;
import com.pawradise.animal_rescue_service.client.dto.MarketplaceOrderLineDTO;
import com.pawradise.animal_rescue_service.client.dto.MarketplaceOrderRequestDTO;
import com.pawradise.animal_rescue_service.client.dto.MarketplaceOrderResponseDTO;
import com.pawradise.animal_rescue_service.client.dto.MarketplaceProductDTO;
import com.pawradise.animal_rescue_service.dto.HybridProcurementRequestDTO;
import com.pawradise.animal_rescue_service.dto.HybridProcurementResponseDTO;
import com.pawradise.animal_rescue_service.dto.MissionLogisticsResponseDTO;
import com.pawradise.animal_rescue_service.dto.MissionResourceBatchRequestDTO;
import com.pawradise.animal_rescue_service.dto.MissionResourceItemRequestDTO;
import com.pawradise.animal_rescue_service.dto.ResourceRequirementCreateDTO;
import com.pawradise.animal_rescue_service.dto.ResourceRequirementResponseDTO;
import com.pawradise.animal_rescue_service.entity.RescueMission;
import com.pawradise.animal_rescue_service.entity.ResourceRequirement;
import com.pawradise.animal_rescue_service.enums.MissionStatus;
import com.pawradise.animal_rescue_service.enums.ResourceStatus;
import com.pawradise.animal_rescue_service.enums.UrgencyLevel;
import com.pawradise.animal_rescue_service.exception.BusinessConflictException;
import com.pawradise.animal_rescue_service.exception.ResourceNotFoundException;
import com.pawradise.animal_rescue_service.mapper.ResourceRequirementMapper;
import com.pawradise.animal_rescue_service.repository.RescueMissionRepository;
import com.pawradise.animal_rescue_service.repository.ResourceRequirementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ResourceRequirementService {

    private static final int DONATION_PAGE_LIMIT = 100;

    private final ResourceRequirementRepository repository;
    private final RescueMissionRepository missionRepository;
    private final ResourceRequirementMapper mapper;
    private final DonationClient donationClient;
    private final MarketplaceClient marketplaceClient;

    @Transactional
    public ResourceRequirementResponseDTO create(ResourceRequirementCreateDTO dto) {
        RescueMission mission = missionRepository.findById(dto.missionId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Mission introuvable : " + dto.missionId()));

        ResourceRequirement saved = repository.save(mapper.toEntity(dto, mission));
        return mapper.toResponse(saved);
    }

    /**
     * Fonctionnalité synchrone #2 (Animal Rescue -> Donation) :
     * Vérifie le catalogue et le stock temps réel dans donation-service,
     * calcule la priorité depuis l'urgence de la mission et soumet la demande logistique.
     */
    @Transactional
    public MissionLogisticsResponseDTO requestResourcesForMission(
            Long missionId, MissionResourceBatchRequestDTO dto) {

        RescueMission mission = validateMissionReadyForResources(missionId);

        List<ResourceRequirement> existingPendingLocal = List.of();
        Map<String, RequestedLine> requestedLines;
        if (dto != null && dto.items() != null && !dto.items().isEmpty()) {
            requestedLines = mergeRequestedItems(dto.items());
        } else {
            existingPendingLocal = repository.findByMissionId(missionId).stream()
                    .filter(r -> r.getStatus() == ResourceStatus.REQUESTED && r.getExternalRequestId() == null)
                    .toList();
            if (existingPendingLocal.isEmpty()) {
                throw new IllegalArgumentException(
                        "Veuillez fournir au moins une ressource ou créer un besoin local sur la mission");
            }
            requestedLines = new LinkedHashMap<>();
            for (ResourceRequirement req : existingPendingLocal) {
                String key = normalizeKey(req.getItemName());
                requestedLines.merge(key,
                        new RequestedLine(req.getItemName().trim(), req.getQuantity()),
                        (a, b) -> new RequestedLine(a.displayName(), a.quantity() + b.quantity()));
            }
        }

        ensureNoActiveDonationRequest(missionId);

        Map<String, DonationResourceDTO> activeCatalogByName = fetchActiveDonationCatalog();
        Map<String, DonationInventoryItemDTO> inventoryByResourceId = fetchDonationInventory();

        List<DonationRequestItemDTO> remoteItems = new ArrayList<>();
        List<DonationResourceDTO> resolvedResources = new ArrayList<>();
        List<Integer> resolvedQuantities = new ArrayList<>();
        List<String> lowStockWarnings = new ArrayList<>();

        for (Map.Entry<String, RequestedLine> entry : requestedLines.entrySet()) {
            String key = entry.getKey();
            int qty = entry.getValue().quantity();

            DonationResourceDTO catalogRes = activeCatalogByName.get(key);
            if (catalogRes == null) {
                throw new ResourceNotFoundException(
                        "Ressource introuvable ou inactive dans Donation : '" + entry.getValue().displayName() + "'");
            }

            DonationInventoryItemDTO inv = inventoryByResourceId.get(catalogRes.id());
            int available = inv != null && inv.quantity() != null ? inv.quantity() : 0;
            if (available < qty) {
                throw new BusinessConflictException(
                        String.format("Stock insuffisant dans Donation pour '%s' (demandé=%d, disponible=%d)",
                                catalogRes.name(), qty, available));
            }

            addLowStockWarningIfNeeded(inv, catalogRes.name(), available, qty, lowStockWarnings);
            remoteItems.add(new DonationRequestItemDTO(catalogRes.id(), qty));
            resolvedResources.add(catalogRes);
            resolvedQuantities.add(qty);
        }

        String computedPriority = mapUrgencyToDonationPriority(mission.getRequest().getUrgencyLevel());
        String note = buildRequestNote(mission, dto != null ? dto.note() : null, lowStockWarnings);

        DonationResourceRequestResponseDTO createdRemote = submitDonationRequest(
                mission, remoteItems, computedPriority, note);

        List<ResourceRequirement> savedRequirements = new ArrayList<>();
        if (!existingPendingLocal.isEmpty()) {
            for (ResourceRequirement local : existingPendingLocal) {
                DonationResourceDTO matched = activeCatalogByName.get(normalizeKey(local.getItemName()));
                if (matched != null) {
                    local.setItemName(matched.name());
                    local.setExternalResourceId(matched.id());
                }
                local.setExternalRequestId(createdRemote.id());
                local.setStatus(ResourceStatus.REQUESTED);
                savedRequirements.add(repository.save(local));
            }
        } else {
            for (int i = 0; i < resolvedResources.size(); i++) {
                DonationResourceDTO res = resolvedResources.get(i);
                savedRequirements.add(saveRequirement(
                        mission, res.name(), resolvedQuantities.get(i),
                        ResourceStatus.REQUESTED, res.id(), createdRemote.id()));
            }
        }

        return new MissionLogisticsResponseDTO(
                mission.getId(),
                mission.getMissionCode(),
                mission.getTeam().getId(),
                createdRemote.id(),
                createdRemote.status(),
                computedPriority,
                lowStockWarnings,
                savedRequirements.stream().map(mapper::toResponse).toList()
        );
    }

    /**
     * Fonctionnalité synchrone multi-microservices #2 (Animal Rescue -> Donation + Marketplace) :
     * Approvisionnement hybride garanti :
     * 1) Utilise en priorité le stock gratuit disponible dans donation-service.
     * 2) Pour les articles absents ou en rupture dans Donation, recherche automatiquement
     *    l'article disponible le moins cher dans marketplace et passe une commande directe.
     */
    @Transactional
    public HybridProcurementResponseDTO procureResourcesHybrid(
            Long missionId, HybridProcurementRequestDTO dto) {

        RescueMission mission = validateMissionReadyForResources(missionId);
        String paymentMethod = resolvePaymentMethod(dto.paymentMethod());
        Map<String, RequestedLine> requestedLines = mergeRequestedItems(dto.items());

        Map<String, DonationResourceDTO> activeCatalogByName = fetchActiveDonationCatalog();
        Map<String, DonationInventoryItemDTO> inventoryByResourceId = fetchDonationInventory();

        List<DonationPlanLine> donationLines = new ArrayList<>();
        List<MarketplacePlanLine> marketplaceLines = new ArrayList<>();
        List<String> lowStockWarnings = new ArrayList<>();
        String targetAnimal = mapAnimalTypeToTargetAnimal(
                mission.getRequest() != null ? mission.getRequest().getAnimalType() : null);

        for (Map.Entry<String, RequestedLine> entry : requestedLines.entrySet()) {
            String key = entry.getKey();
            String displayName = entry.getValue().displayName();
            int qty = entry.getValue().quantity();

            DonationResourceDTO donationRes = activeCatalogByName.get(key);
            if (donationRes != null) {
                DonationInventoryItemDTO inv = inventoryByResourceId.get(donationRes.id());
                int available = inv != null && inv.quantity() != null ? inv.quantity() : 0;
                if (available >= qty) {
                    addLowStockWarningIfNeeded(inv, donationRes.name(), available, qty, lowStockWarnings);
                    donationLines.add(new DonationPlanLine(donationRes, qty));
                    continue;
                }
            }

            // Repli synchrone sur marketplace lorsque Donation est absent ou en rupture
            MarketplaceProductDTO chosenProduct = findBestMarketplaceProduct(
                    displayName, qty, targetAnimal, donationRes != null);
            marketplaceLines.add(new MarketplacePlanLine(chosenProduct, qty));
        }

        if (!donationLines.isEmpty()) {
            ensureNoActiveDonationRequest(missionId);
        }

        List<ResourceRequirement> savedRequirements = new ArrayList<>();

        String donationReqId = null;
        String donationPriority = null;
        if (!donationLines.isEmpty()) {
            donationPriority = mapUrgencyToDonationPriority(mission.getRequest().getUrgencyLevel());
            String note = buildRequestNote(mission, dto.note(), lowStockWarnings);
            List<DonationRequestItemDTO> donationItems = donationLines.stream()
                    .map(l -> new DonationRequestItemDTO(l.resource().id(), l.quantity()))
                    .toList();

            DonationResourceRequestResponseDTO createdRemote = submitDonationRequest(
                    mission, donationItems, donationPriority, note);
            donationReqId = createdRemote.id();

            for (DonationPlanLine line : donationLines) {
                savedRequirements.add(saveRequirement(
                        mission, line.resource().name(), line.quantity(),
                        ResourceStatus.REQUESTED, line.resource().id(), donationReqId));
            }
        }

        Long marketplaceOrderId = null;
        String trackingNumber = null;
        BigDecimal totalAmount = BigDecimal.ZERO;
        String paymentStatus = null;
        if (!marketplaceLines.isEmpty()) {
            String shippingAddress = (mission.getRequest() != null && mission.getRequest().getLocationAddress() != null)
                    ? mission.getRequest().getLocationAddress()
                    : mission.getTeam().getBaseZone();

            MarketplaceOrderRequestDTO orderPayload = new MarketplaceOrderRequestDTO(
                    "RESCUE-TEAM-" + mission.getTeam().getId(),
                    shippingAddress,
                    paymentMethod,
                    marketplaceLines.stream()
                            .map(l -> new MarketplaceOrderLineDTO(l.product().id(), l.quantity()))
                            .toList()
            );

            MarketplaceOrderResponseDTO orderResponse = RemoteServiceHelper.execute(
                    "Marketplace",
                    "Impossible de créer la commande sur Marketplace",
                    () -> marketplaceClient.createDirectOrder(orderPayload));

            marketplaceOrderId = orderResponse.id();
            trackingNumber = orderResponse.trackingNumber();
            totalAmount = orderResponse.totalAmount() != null ? orderResponse.totalAmount() : BigDecimal.ZERO;
            paymentStatus = orderResponse.paymentStatus();

            for (MarketplacePlanLine line : marketplaceLines) {
                savedRequirements.add(saveRequirement(
                        mission,
                        line.product().name(),
                        line.quantity(),
                        ResourceStatus.ALLOCATED,
                        "MKT-PROD-" + line.product().id(),
                        "MKT-ORDER-" + marketplaceOrderId));
            }
        }

        String summary = String.format(
                "Approvisionnement hybride pour %s : %d article(s) via Donation%s, %d article(s) via Marketplace%s",
                mission.getMissionCode(),
                donationLines.size(),
                donationReqId != null ? " (demande #" + donationReqId + ")" : "",
                marketplaceLines.size(),
                marketplaceOrderId != null
                        ? " (commande #" + marketplaceOrderId + ", total=" + totalAmount + ")"
                        : "");

        return new HybridProcurementResponseDTO(
                mission.getId(),
                mission.getMissionCode(),
                mission.getTeam().getId(),
                donationReqId,
                donationPriority,
                lowStockWarnings,
                marketplaceOrderId,
                trackingNumber,
                totalAmount,
                paymentStatus,
                savedRequirements.stream().map(mapper::toResponse).toList(),
                summary
        );
    }

    /**
     * Synchronise les statuts locaux des ResourceRequirement avec l'état de la demande dans donation-service.
     */
    @Transactional
    public MissionLogisticsResponseDTO syncResourcesWithDonation(Long missionId) {
        RescueMission mission = missionRepository.findById(missionId)
                .orElseThrow(() -> new ResourceNotFoundException("Mission introuvable : " + missionId));

        DonationPageResponseDTO<DonationResourceRequestResponseDTO> page = RemoteServiceHelper.execute(
                "Donation",
                "Demande introuvable dans Donation pour la mission #" + missionId,
                () -> donationClient.getRequestsByMission(String.valueOf(missionId), DONATION_PAGE_LIMIT));

        if (page == null || page.items() == null || page.items().isEmpty()) {
            throw new ResourceNotFoundException(
                    "Aucune demande logistique trouvée dans Donation pour la mission #" + missionId);
        }

        DonationResourceRequestResponseDTO latest = page.items().get(0);
        ResourceStatus targetStatus = mapDonationStatusToLocal(latest.status());

        List<ResourceRequirement> localList = repository.findByMissionId(missionId);
        for (ResourceRequirement req : localList) {
            if (req.getExternalRequestId() == null || req.getExternalRequestId().equals(latest.id())) {
                req.setExternalRequestId(latest.id());
                req.setStatus(targetStatus);
                repository.save(req);
            }
        }

        return new MissionLogisticsResponseDTO(
                mission.getId(),
                mission.getMissionCode(),
                mission.getTeam() != null ? mission.getTeam().getId() : null,
                latest.id(),
                latest.status(),
                latest.priority(),
                List.of(),
                localList.stream().map(mapper::toResponse).toList()
        );
    }

    @Transactional(readOnly = true)
    public List<ResourceRequirementResponseDTO> findAll(ResourceStatus status, Long missionId) {
        List<ResourceRequirement> resources;
        if (missionId != null) {
            resources = repository.findByMissionId(missionId);
        } else if (status != null) {
            resources = repository.findByStatus(status);
        } else {
            resources = repository.findAll();
        }
        return resources.stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ResourceRequirementResponseDTO findById(Long id) {
        return mapper.toResponse(getEntity(id));
    }

    @Transactional
    public ResourceRequirementResponseDTO update(Long id, ResourceRequirementCreateDTO dto) {
        ResourceRequirement existing = getEntity(id);
        if (dto.missionId() != null && existing.getMission() != null
                && !dto.missionId().equals(existing.getMission().getId())) {
            RescueMission targetMission = missionRepository.findById(dto.missionId())
                    .orElseThrow(() -> new ResourceNotFoundException("Mission introuvable : " + dto.missionId()));
            existing.setMission(targetMission);
        }
        mapper.updateEntity(existing, dto);
        return mapper.toResponse(repository.save(existing));
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(getEntity(id));
    }

    private RescueMission validateMissionReadyForResources(Long missionId) {
        RescueMission mission = missionRepository.findById(missionId)
                .orElseThrow(() -> new ResourceNotFoundException("Mission introuvable : " + missionId));

        if (mission.getStatus() == MissionStatus.COMPLETED) {
            throw new BusinessConflictException(
                    "Impossible de demander des ressources pour la mission #" + missionId + " déjà terminée");
        }
        if (mission.getTeam() == null) {
            throw new BusinessConflictException(
                    "Une équipe doit être affectée à la mission #" + missionId + " avant de demander des ressources");
        }
        return mission;
    }

    private Map<String, RequestedLine> mergeRequestedItems(List<MissionResourceItemRequestDTO> items) {
        Map<String, RequestedLine> merged = new LinkedHashMap<>();
        for (MissionResourceItemRequestDTO item : items) {
            String key = normalizeKey(item.itemName());
            merged.merge(key,
                    new RequestedLine(item.itemName().trim(), item.quantity()),
                    (a, b) -> new RequestedLine(a.displayName(), a.quantity() + b.quantity()));
        }
        return merged;
    }

    private void ensureNoActiveDonationRequest(Long missionId) {
        DonationPageResponseDTO<DonationResourceRequestResponseDTO> existingRemote = RemoteServiceHelper.execute(
                "Donation",
                "Demande introuvable dans Donation",
                () -> donationClient.getRequestsByMission(String.valueOf(missionId), DONATION_PAGE_LIMIT));

        if (existingRemote != null && existingRemote.items() != null) {
            for (DonationResourceRequestResponseDTO remoteReq : existingRemote.items()) {
                if ("PENDING".equalsIgnoreCase(remoteReq.status())
                        || "APPROVED".equalsIgnoreCase(remoteReq.status())
                        || "FULFILLED".equalsIgnoreCase(remoteReq.status())) {
                    throw new BusinessConflictException(
                            "Une demande logistique active (#" + remoteReq.id()
                                    + ", statut=" + remoteReq.status()
                                    + ") existe déjà dans Donation pour la mission #" + missionId);
                }
            }
        }
    }

    private Map<String, DonationResourceDTO> fetchActiveDonationCatalog() {
        DonationPageResponseDTO<DonationResourceDTO> catalogPage = RemoteServiceHelper.execute(
                "Donation",
                "Catalogue Donation introuvable",
                () -> donationClient.getResources(DONATION_PAGE_LIMIT));

        Map<String, DonationResourceDTO> map = new LinkedHashMap<>();
        if (catalogPage != null && catalogPage.items() != null) {
            for (DonationResourceDTO res : catalogPage.items()) {
                if (res.name() != null && Boolean.TRUE.equals(res.active())) {
                    map.putIfAbsent(normalizeKey(res.name()), res);
                }
            }
        }
        return map;
    }

    private Map<String, DonationInventoryItemDTO> fetchDonationInventory() {
        DonationPageResponseDTO<DonationInventoryItemDTO> inventoryPage = RemoteServiceHelper.execute(
                "Donation",
                "Inventaire Donation introuvable",
                () -> donationClient.getInventory(DONATION_PAGE_LIMIT));

        Map<String, DonationInventoryItemDTO> map = new LinkedHashMap<>();
        if (inventoryPage != null && inventoryPage.items() != null) {
            for (DonationInventoryItemDTO inv : inventoryPage.items()) {
                if (inv.resourceId() != null && inv.resourceId().id() != null) {
                    map.put(inv.resourceId().id(), inv);
                }
            }
        }
        return map;
    }

    private DonationResourceRequestResponseDTO submitDonationRequest(
            RescueMission mission,
            List<DonationRequestItemDTO> items,
            String priority,
            String note) {
        DonationResourceRequestCreateDTO remotePayload = new DonationResourceRequestCreateDTO(
                "RESCUE_TEAM",
                String.valueOf(mission.getTeam().getId()),
                String.valueOf(mission.getId()),
                items,
                priority,
                note
        );
        return RemoteServiceHelper.execute(
                "Donation",
                "Impossible de créer la demande dans Donation",
                () -> donationClient.createResourceRequest(remotePayload));
    }

    private MarketplaceProductDTO findBestMarketplaceProduct(
            String itemName, int quantity, String targetAnimal, boolean existedInDonation) {

        List<MarketplaceProductDTO> raw = RemoteServiceHelper.execute(
                "Marketplace",
                "Catalogue Marketplace introuvable",
                () -> marketplaceClient.searchProducts(null, itemName));

        String normSearch = normalizeKey(itemName);
        List<MarketplaceProductDTO> matchingName = raw == null ? List.of() : raw.stream()
                .filter(p -> p.name() != null && normalizeKey(p.name()).contains(normSearch))
                .toList();

        if (matchingName.isEmpty()) {
            if (existedInDonation) {
                throw new BusinessConflictException(
                        "Stock insuffisant dans Donation pour '" + itemName
                                + "' et aucun équivalent trouvé sur Marketplace");
            }
            throw new ResourceNotFoundException(
                    "Ressource '" + itemName + "' introuvable dans Donation et sur Marketplace");
        }

        Comparator<MarketplaceProductDTO> bestComparator = Comparator
                .comparingInt((MarketplaceProductDTO p) ->
                        (targetAnimal != null && targetAnimal.equalsIgnoreCase(p.targetAnimal())) ? 0 : 1)
                .thenComparing(p -> p.price() != null ? p.price() : BigDecimal.ZERO);

        return matchingName.stream()
                .filter(p -> p.available() && p.stockQuantity() >= quantity)
                .min(bestComparator)
                .orElseThrow(() -> new BusinessConflictException(
                        "Stock insuffisant dans Donation et sur Marketplace pour '" + itemName
                                + "' (quantité demandée=" + quantity + ")"));
    }

    private ResourceRequirement saveRequirement(
            RescueMission mission,
            String itemName,
            int quantity,
            ResourceStatus status,
            String externalResourceId,
            String externalRequestId) {
        ResourceRequirement req = new ResourceRequirement();
        req.setItemName(itemName);
        req.setQuantity(quantity);
        req.setStatus(status);
        req.setExternalResourceId(externalResourceId);
        req.setExternalRequestId(externalRequestId);
        req.setMission(mission);
        return repository.save(req);
    }

    private void addLowStockWarningIfNeeded(
            DonationInventoryItemDTO inv,
            String resourceName,
            int available,
            int requestedQty,
            List<String> lowStockWarnings) {
        int threshold = inv != null && inv.minThreshold() != null ? inv.minThreshold() : 0;
        int remaining = available - requestedQty;
        if (remaining <= threshold) {
            lowStockWarnings.add(String.format(
                    "Stock faible après demande pour '%s' : reste %d (seuil=%d)",
                    resourceName, remaining, threshold));
        }
    }

    private String resolvePaymentMethod(String method) {
        if (method == null || method.isBlank()) {
            return "CASH_ON_DELIVERY";
        }
        String normalized = method.trim().toUpperCase(Locale.ROOT);
        if (!normalized.equals("CASH_ON_DELIVERY") && !normalized.equals("CARD_TEST")) {
            throw new IllegalArgumentException(
                    "Mode de paiement invalide : " + method + " (attendu : CASH_ON_DELIVERY ou CARD_TEST)");
        }
        return normalized;
    }

    private String mapAnimalTypeToTargetAnimal(String animalType) {
        if (animalType == null || animalType.isBlank()) {
            return null;
        }
        String norm = animalType.trim().toLowerCase(Locale.ROOT);
        if (norm.contains("dog") || norm.contains("chien")) return "DOG";
        if (norm.contains("cat") || norm.contains("chat")) return "CAT";
        if (norm.contains("bird") || norm.contains("oiseau")) return "BIRD";
        if (norm.contains("fish") || norm.contains("poisson")) return "FISH";
        if (norm.contains("rodent") || norm.contains("lapin") || norm.contains("rongeur")) return "RODENT";
        return null;
    }

    private String normalizeKey(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private String mapUrgencyToDonationPriority(UrgencyLevel urgency) {
        if (urgency == null) {
            return "NORMAL";
        }
        return switch (urgency) {
            case CRITICAL -> "URGENT";
            case HIGH -> "HIGH";
            case MEDIUM -> "NORMAL";
            case LOW -> "LOW";
        };
    }

    private ResourceStatus mapDonationStatusToLocal(String donationStatus) {
        if (donationStatus == null) {
            return ResourceStatus.REQUESTED;
        }
        return switch (donationStatus.trim().toUpperCase(Locale.ROOT)) {
            case "APPROVED", "FULFILLED" -> ResourceStatus.ALLOCATED;
            case "REJECTED" -> ResourceStatus.REJECTED;
            default -> ResourceStatus.REQUESTED;
        };
    }

    private String buildRequestNote(RescueMission mission, String customNote, List<String> warnings) {
        StringBuilder sb = new StringBuilder("Mission ").append(mission.getMissionCode());
        if (mission.getRequest() != null && mission.getRequest().getLocationAddress() != null) {
            sb.append(" (").append(mission.getRequest().getLocationAddress()).append(")");
        }
        if (customNote != null && !customNote.isBlank()) {
            sb.append(" - ").append(customNote.trim());
        }
        if (!warnings.isEmpty()) {
            sb.append(" | Alertes: ").append(String.join("; ", warnings));
        }
        return sb.toString();
    }

    private ResourceRequirement getEntity(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Ressource introuvable : " + id));
    }

    private record RequestedLine(String displayName, int quantity) {
    }

    private record DonationPlanLine(DonationResourceDTO resource, int quantity) {
    }

    private record MarketplacePlanLine(MarketplaceProductDTO product, int quantity) {
    }
}
