package com.example.aicustomerservice.knowledge;

import com.example.aicustomerservice.knowledge.controller.KnowledgeController;
import com.example.aicustomerservice.knowledge.dto.KnowledgeSearchRequest;
import com.example.aicustomerservice.knowledge.service.KnowledgeService;
import com.example.aicustomerservice.service.JwtAuthenticationFilter;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KnowledgeControllerTest {

    @Test
    void searchUsesAuthenticatedUserInsteadOfRequestUserId() {
        KnowledgeService knowledgeService = mock(KnowledgeService.class);
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal())
                .thenReturn(new JwtAuthenticationFilter.AuthenticatedUser(42L, "tester"));

        KnowledgeController controller = new KnowledgeController(knowledgeService);
        controller.search(new KnowledgeSearchRequest("private question", null, 5, 999L), authentication);

        verify(knowledgeService).search("private question", null, 5, 42L);
    }
}
