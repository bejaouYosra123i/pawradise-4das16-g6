package tn.esprit.marketplace.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Seller shop profile payload")
public record SellerProfileRequest(
        @Schema(description = "Shop display name", example = "PawCare Tunis")
        @NotBlank String shopName,
        @Schema(description = "Business contact email", example = "contact@pawcare.tn")
        @NotBlank @Email String email
) {
}
