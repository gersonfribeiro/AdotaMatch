package br.com.adotamatch.features.adopter.controller

import br.com.adotamatch.features.adopter.dto.CAdoptionIntentRequest
import br.com.adotamatch.features.adopter.dto.CAdoptionIntentResponse
import br.com.adotamatch.features.adopter.service.CAdoptionIntentService
import br.com.adotamatch.features.auth.domain.EUserRole
import br.com.adotamatch.features.auth.service.CAuthService
import br.com.adotamatch.features.pet.service.CPetService
import jakarta.validation.Valid
import org.springframework.web.server.ResponseStatusException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

/**
 * @description Controller REST para registro de intenções e manifestações de interesse na adoção.
 */
@RestController
@RequestMapping("/api/v1/adoptions")
class CAdoptionIntentController(
    private val adoptionIntentService: CAdoptionIntentService,
    private val authService: CAuthService,
    private val petService: CPetService
) {

    /**
     * @description Submete uma manifestação de interesse de adoção.
     * @param pRequest Dados do adotante, justificativa e escore alcançado.
     * @returns Resposta HTTP 201 Created com o protocolo gerado.
     */
    @PostMapping("/intent")
    fun submitIntent(
        @Valid @RequestBody pRequest: CAdoptionIntentRequest,
        @RequestHeader(name = "Authorization", required = false) pAuthorization: String?
    ): ResponseEntity<CAdoptionIntentResponse> {
        val user = authService.requireUser(pAuthorization)
        if (user.role != EUserRole.ADOPTER) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Operação exclusiva de adotantes.")
        }
        val pet = petService.findById(pRequest.petId)
        val response = adoptionIntentService.submitIntent(pRequest.copy(adopterEmail = user.email, petName = pet.name))
        return ResponseEntity.status(HttpStatus.CREATED).body(response)
    }

    /**
     * @description Lista os interessados em um determinado animal para a ONG ou Pet Shop.
     * @param pPetId Identificador do animal.
     * @returns Resposta HTTP contendo a lista de interessados ranqueada por afinidade.
     */
    @GetMapping("/intent/pet/{pPetId}")
    fun findByPetId(
        @PathVariable pPetId: Long,
        @RequestHeader(name = "Authorization", required = false) pAuthorization: String?
    ): ResponseEntity<List<CAdoptionIntentResponse>> {
        val user = authService.requireUser(pAuthorization)
        if (user.role == EUserRole.ADOPTER || petService.findById(pPetId).registeredByUserId != user.id) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Operação exclusiva do mantenedor do animal.")
        }
        val intents = adoptionIntentService.findByPetId(pPetId)
        return ResponseEntity.ok(intents)
    }

    /**
     * @description Lista as intenções de adoção submetidas pelo usuário autenticado.
     * @param pAuthorization Cabeçalho com o token da sessão.
     * @returns Resposta HTTP contendo a lista de manifestações de interesse.
     */
    @GetMapping("/intent/my")
    fun findMyIntents(
        @RequestHeader(name = "Authorization", required = false) pAuthorization: String?
    ): ResponseEntity<List<CAdoptionIntentResponse>> {
        val user = authService.requireUser(pAuthorization)
        val intents = adoptionIntentService.findByAdopterEmail(user.email)
        return ResponseEntity.ok(intents)
    }
}
