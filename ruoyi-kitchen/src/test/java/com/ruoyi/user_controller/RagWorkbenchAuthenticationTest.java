package com.ruoyi.user_controller;

import com.mashang.domain.entity.AppLoginUser;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.mapper.RagDocumentMapper;
import com.ruoyi.rag.*;
import com.ruoyi.service.IRagService;
import com.ruoyi.service.impl.RagServiceImpl;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RagWorkbenchAuthenticationTest {
    private AiRagController controller;
    private MockMvc mvc;
    @BeforeEach void setup() {
        var properties = new RagProperties();
        var index = mock(RagIndexService.class); when(index.indexName()).thenReturn("test-index");
        var workbench = new RagWorkbenchService(mock(RagDocumentMapper.class), index, properties);
        controller = new AiRagController(mock(IRagService.class), mock(RagServiceImpl.class), mock(RagEvaluator.class),
                properties, mock(ObjectProvider.class), new DocumentParser(properties), workbench);
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    private void authenticated(Object principal) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }
    @Test void backendLoginUsesWorkbenchWithoutAppLoginAndCannotChooseAnotherOwner() throws Exception {
        var user = new LoginUser(); user.setUserId(1L); authenticated(user);
        mvc.perform(get("/ragWorkbench/workbench/config").param("userId", "999"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.userId").value(1));
    }
    @Test void originalAppEndpointStillUsesItsAuthenticatedUser() throws Exception {
        var user = new AppLoginUser(); user.setUserId(2L); authenticated(user);
        mvc.perform(get("/aiRag/workbench/config").param("userId", "999"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.userId").value(2));
    }
    @Test void missingAnonymousAndUnverifiedPrincipalsAreRejected() {
        assertEquals(401, assertThrows(ServiceException.class, controller::workbenchConfig).getCode());
        authenticated("anonymousUser");
        assertEquals(401, assertThrows(ServiceException.class, controller::workbenchConfig).getCode());
        var user = new LoginUser(); user.setUserId(1L);
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.unauthenticated(user, null));
        assertEquals(401, assertThrows(ServiceException.class, controller::workbenchConfig).getCode());
    }
}
