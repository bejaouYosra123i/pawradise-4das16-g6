package tn.esprit.marketplace.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.marketplace.client.AdoptionClient;
import tn.esprit.marketplace.client.VetCareClient;
import tn.esprit.marketplace.dto.AnimalRecommendationResponse;
import tn.esprit.marketplace.dto.ProductRecommendationResponse;
import tn.esprit.marketplace.dto.ProductRequest;
import tn.esprit.marketplace.dto.ProductResponse;
import tn.esprit.marketplace.entity.Category;
import tn.esprit.marketplace.entity.Product;
import tn.esprit.marketplace.entity.Seller;
import tn.esprit.marketplace.entity.enums.SellerStatus;
import tn.esprit.marketplace.entity.enums.TargetAnimal;
import tn.esprit.marketplace.exception.ResourceNotFoundException;
import tn.esprit.marketplace.repository.CategoryRepository;
import tn.esprit.marketplace.repository.ProductRepository;
import tn.esprit.marketplace.repository.SellerRepository;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional
public class ProductService {

    private final ProductRepository productRepository;
    private final SellerRepository sellerRepository;
    private final CategoryRepository categoryRepository;
    private final AdoptionClient adoptionClient;
    private final VetCareClient vetCareClient;

    public ProductResponse create(ProductRequest request) {
        Seller seller = sellerRepository.findById(request.sellerId())
                .orElseThrow(() -> new ResourceNotFoundException("Vendeur", request.sellerId()));
        if (seller.getStatus() != SellerStatus.ACTIVE) {
            throw new IllegalStateException("Seul un vendeur actif peut ajouter des produits");
        }
        Category category = getCategory(request.categoryId());

        Product product = new Product();
        product.setSeller(seller);
        apply(product, request, category);
        return toResponse(productRepository.save(product));
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> findAll(Long categoryId, Long sellerId, TargetAnimal targetAnimal, String search) {
        List<Product> products;
        if (categoryId != null) {
            products = productRepository.findByCategoryId(categoryId);
        } else if (sellerId != null) {
            products = productRepository.findBySellerId(sellerId);
        } else if (targetAnimal != null) {
            products = productRepository.findByTargetAnimal(targetAnimal);
        } else if (search != null && !search.isBlank()) {
            products = productRepository.findByNameContainingIgnoreCase(search);
        } else {
            products = productRepository.findAll();
        }
        return products.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse findById(Long id) {
        return toResponse(getEntity(id));
    }

    // M2 (Marketplace <-> Adoption + VetCare) : recommandations filtrees selon espece, allergies et vaccins
    @Transactional(readOnly = true)
    public AnimalRecommendationResponse recommendForAnimal(Long animalId, TargetAnimal explicitSpecies) {
        Optional<AdoptionClient.AnnonceDto> annonce = adoptionClient.findAnnonceByAnimalId(String.valueOf(animalId));
        TargetAnimal species = explicitSpecies != null
                ? explicitSpecies
                : annonce.map(a -> detectSpecies(a.description())).orElse(null);

        Optional<VetCareClient.MedicalRecordDto> record = vetCareClient.getMedicalRecord(animalId);
        VetCareClient.VaccinationStatusDto vaccination = vetCareClient.getVaccinationStatus(animalId);

        String allergiesRaw = record.map(VetCareClient.MedicalRecordDto::allergies).orElse("");
        String chronicRaw = record.map(VetCareClient.MedicalRecordDto::chronicConditions).orElse("");
        List<String> allergenTokens = parseTokens(allergiesRaw);
        List<String> overdueVaccines = vaccination.overdueVaccines() == null ? List.of() : vaccination.overdueVaccines();
        boolean needsVaccineSupport = !vaccination.upToDate() || !overdueVaccines.isEmpty();

        List<ProductRecommendationResponse> recommendations = new ArrayList<>();
        for (Product product : productRepository.findAll()) {
            if (!product.isAvailable()) {
                continue;
            }
            String text = ((product.getName() == null ? "" : product.getName()) + " "
                    + (product.getDescription() == null ? "" : product.getDescription())).toLowerCase(Locale.ROOT);

            boolean containsAllergen = allergenTokens.stream().anyMatch(text::contains);
            if (containsAllergen) {
                continue;
            }

            int score = 10;
            List<String> reasons = new ArrayList<>();

            if (species != null && product.getTargetAnimal() == species) {
                score += 30;
                reasons.add("Adapte a l'espece (" + species + ")");
            }
            if (!allergenTokens.isEmpty()) {
                score += 25;
                reasons.add("Compatible hypoallergenique (sans : " + allergiesRaw + ")");
            }
            if (needsVaccineSupport && isHealthRelated(text, product.getCategory().getName())) {
                score += 25;
                String details = overdueVaccines.isEmpty() ? "rappel" : String.join(", ", overdueVaccines);
                reasons.add("Recommande : vaccin a renouveler (" + details + ")");
            }
            if (!chronicRaw.isBlank() && isHealthRelated(text, product.getCategory().getName())) {
                score += 15;
                reasons.add("Soutien condition chronique (" + chronicRaw + ")");
            }
            if (reasons.isEmpty()) {
                reasons.add("Disponible en stock");
            }

            recommendations.add(new ProductRecommendationResponse(toResponse(product), score, reasons));
        }

        recommendations.sort(Comparator.comparingInt(ProductRecommendationResponse::score).reversed());

        return new AnimalRecommendationResponse(
                animalId,
                species,
                allergiesRaw.isBlank() ? null : allergiesRaw,
                vaccination.upToDate(),
                overdueVaccines,
                recommendations
        );
    }

    private TargetAnimal detectSpecies(String description) {
        if (description == null) {
            return null;
        }
        String d = description.toLowerCase(Locale.ROOT);
        if (d.contains("chien") || d.contains("dog")) return TargetAnimal.DOG;
        if (d.contains("chat") || d.contains("cat")) return TargetAnimal.CAT;
        if (d.contains("oiseau") || d.contains("bird")) return TargetAnimal.BIRD;
        if (d.contains("poisson") || d.contains("fish")) return TargetAnimal.FISH;
        if (d.contains("rongeur") || d.contains("lapin") || d.contains("rodent")) return TargetAnimal.RODENT;
        return null;
    }

    private List<String> parseTokens(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.toLowerCase(Locale.ROOT).split("[,;\\s]+"))
                .map(String::trim)
                .filter(s -> s.length() >= 3)
                .toList();
    }

    private boolean isHealthRelated(String text, String categoryName) {
        String combined = text + " " + (categoryName == null ? "" : categoryName.toLowerCase(Locale.ROOT));
        return combined.contains("soin") || combined.contains("vitamine") || combined.contains("immun")
                || combined.contains("sante") || combined.contains("santé") || combined.contains("care")
                || combined.contains("health") || combined.contains("complement") || combined.contains("complément");
    }

    public ProductResponse update(Long id, ProductRequest request) {
        Product product = getEntity(id);
        if (!product.getSeller().getId().equals(request.sellerId())) {
            throw new IllegalArgumentException("Le vendeur d'un produit ne peut pas etre modifie");
        }
        apply(product, request, getCategory(request.categoryId()));
        return toResponse(productRepository.save(product));
    }

    public void delete(Long id) {
        productRepository.delete(getEntity(id));
    }

    private void apply(Product product, ProductRequest request, Category category) {
        product.setName(request.name());
        product.setDescription(request.description());
        product.updatePrice(request.price());
        product.setImageUrl(request.imageUrl());
        product.setTargetAnimal(request.targetAnimal());
        product.setStockQuantity(request.stockQuantity());
        product.setLowStockThreshold(request.lowStockThreshold());
        product.setCategory(category);
    }

    private Product getEntity(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Produit", id));
    }

    private Category getCategory(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categorie", id));
    }

    private ProductResponse toResponse(Product p) {
        return new ProductResponse(
                p.getId(), p.getName(), p.getDescription(), p.getPrice(), p.getImageUrl(),
                p.getTargetAnimal(), p.getStockQuantity(), p.isAvailable(), p.isLowStock(),
                p.getSeller().getId(), p.getSeller().getShopName(),
                p.getCategory().getId(), p.getCategory().getName());
    }
}