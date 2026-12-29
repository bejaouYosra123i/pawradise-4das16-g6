package com.pawradise.lostandfoundservice;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/lost-and-found")
@Tag(name = "Health", description = "Endpoint de vérification du service Lost & Found")
public class HelloController {

    @Operation(summary = "Vérifier que le service Lost & Found répond")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Message de salutation du service"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis")
    })
    @GetMapping("/hello")
    public String hello() {
        return "Hello from lost-and-found-service";
    }
}
