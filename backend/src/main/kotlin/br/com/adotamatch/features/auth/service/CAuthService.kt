package br.com.adotamatch.features.auth.service

import br.com.adotamatch.features.auth.domain.CUser
import br.com.adotamatch.features.auth.dto.CUserAuthResponse
import br.com.adotamatch.features.auth.dto.CUserLoginRequest
import br.com.adotamatch.features.auth.dto.CUserRegisterRequest
import br.com.adotamatch.features.auth.repository.IUserRepository
import org.springframework.stereotype.Service
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import org.springframework.transaction.annotation.Transactional
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * @description Serviço responsável pelas regras de autenticação, registro e geração de sessão de usuários.
 */
@Service
class CAuthService(
    private val userRepository: IUserRepository
) {
    private data class CSession(val userId: Long, val expiresAt: Instant)

    private val sessions = ConcurrentHashMap<String, CSession>()
    private val random = SecureRandom()

    /**
     * @description Cadastra um novo usuário vinculando seu papel de acesso.
     * @param pRequest Dados do cadastro.
     * @returns Resposta com dados do perfil e token gerado.
     */
    @Transactional
    fun register(pRequest: CUserRegisterRequest): CUserAuthResponse {
        val cleanEmail = pRequest.email.trim().lowercase()
        if (userRepository.existsByEmail(cleanEmail)) {
            throw IllegalArgumentException("Já existe um usuário cadastrado com o e-mail informado.")
        }

        val hashedPassword = hashPassword(pRequest.password)
        val user = CUser(
            name = pRequest.name.trim(),
            email = cleanEmail,
            passwordHash = hashedPassword,
            role = pRequest.role,
            phone = pRequest.phone.trim(),
            city = pRequest.city.trim(),
            document = pRequest.document?.trim(),
            organizationName = pRequest.organizationName?.trim()
        )

        val saved = userRepository.save(user)
        val token = generateToken(saved)

        return toAuthResponse(saved, token)
    }

    /**
     * @description Realiza a autenticação por e-mail e senha.
     * @param pRequest Credenciais de login.
     * @returns Resposta com dados do perfil e token gerado.
     */
    @Transactional
    fun login(pRequest: CUserLoginRequest): CUserAuthResponse {
        val cleanEmail = pRequest.email.trim().lowercase()
        val user = userRepository.findByEmail(cleanEmail)
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail ou senha incorretos.")

        if (!matchesPassword(pRequest.password, user.passwordHash)) {
            throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail ou senha incorretos.")
        }
        if (!user.passwordHash.contains(':')) {
            user.passwordHash = hashPassword(pRequest.password)
        }

        val token = generateToken(user)
        return toAuthResponse(user, token)
    }

    /** @description Recupera a identidade associada à sessão enviada no cabeçalho. */
    @Transactional(readOnly = true)
    fun requireUser(pAuthorization: String?): CUser {
        val token = readToken(pAuthorization)
        val session = sessions[token]
        if (session == null || !session.expiresAt.isAfter(Instant.now())) {
            if (session != null) sessions.remove(token, session)
            throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sessão inválida ou expirada.")
        }
        return userRepository.findById(session.userId).orElseThrow {
            ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sessão inválida ou expirada.")
        }
    }

    /** @description Retorna apenas o perfil associado à sessão atual. */
    @Transactional(readOnly = true)
    fun currentProfile(pAuthorization: String?): CUserAuthResponse =
        toAuthResponse(requireUser(pAuthorization), readToken(pAuthorization))

    /** @description Invalida a sessão quando o usuário sai. */
    fun logout(pAuthorization: String?) {
        sessions.remove(readToken(pAuthorization))
    }

    private fun readToken(pAuthorization: String?): String =
        pAuthorization?.takeIf { it.startsWith("Bearer ", ignoreCase = true) }
            ?.substring(7)?.takeIf { it.length == 43 }
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sessão obrigatória.")

    private fun hashPassword(pRaw: String): String {
        val salt = ByteArray(16).also(random::nextBytes)
        val encoder = Base64.getEncoder()
        return encoder.encodeToString(salt) + ":" + encoder.encodeToString(derivePassword(pRaw, salt))
    }

    private fun matchesPassword(pRaw: String, pStored: String): Boolean {
        val encoded = pStored.split(':', limit = 2)
        val decoder = Base64.getDecoder()
        val expected = decoder.decode(encoded.last())
        val actual = if (encoded.size == 2) {
            derivePassword(pRaw, decoder.decode(encoded.first()))
        } else {
            MessageDigest.getInstance("SHA-256").digest(pRaw.toByteArray(StandardCharsets.UTF_8))
        }
        return MessageDigest.isEqual(actual, expected)
    }

    private fun derivePassword(pRaw: String, pSalt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pRaw.toCharArray(), pSalt, 600_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun generateToken(pUser: CUser): String {
        val now = Instant.now()
        sessions.entries.removeIf { !it.value.expiresAt.isAfter(now) }
        val token = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))
        sessions[token] = CSession(requireNotNull(pUser.id), now.plus(Duration.ofHours(8)))
        return token
    }

    private fun toAuthResponse(pUser: CUser, pToken: String): CUserAuthResponse {
        return CUserAuthResponse(
            id = pUser.id ?: 0L,
            name = pUser.name,
            email = pUser.email,
            role = pUser.role,
            phone = pUser.phone,
            city = pUser.city,
            document = pUser.document,
            organizationName = pUser.organizationName,
            token = pToken
        )
    }
}
