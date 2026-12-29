package tn.esprit.marketplace.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.marketplace.config.OpenApiConfig;
import tn.esprit.marketplace.entity.Coupon;
import tn.esprit.marketplace.repository.CouponRepository;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@Tag(name = "Coupons", description = "Discount coupons issued upon completed adoptions")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/api/coupons")
@RequiredArgsConstructor
public class CouponController {

    private final CouponRepository couponRepository;

    @Operation(summary = "List all coupons", description = "Requires role ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Coupons returned"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Role ADMIN required")
    })
    @GetMapping
    public List<Coupon> findAll() {
        return couponRepository.findAll();
    }

    @Operation(summary = "List coupons for a user", description = "Requires role BUYER or SELLER matching the authenticated JWT subject.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User coupons returned"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Access denied")
    })
    @GetMapping("/user/{userId}")
    public List<Coupon> findByUser(
            @PathVariable String userId,
            JwtAuthenticationToken authentication) {

        if (!userId.equals(
                authentication.getToken().getSubject())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Acces interdit a ces coupons");
        }

        return couponRepository
                .findByUserIdOrderByCreatedAtDesc(userId);
    }
}
