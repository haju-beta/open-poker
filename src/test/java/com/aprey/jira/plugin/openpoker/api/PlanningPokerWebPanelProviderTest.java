package com.aprey.jira.plugin.openpoker.api;

import com.aprey.jira.plugin.openpoker.EstimationUnit;
import com.aprey.jira.plugin.openpoker.PokerSession;
import com.aprey.jira.plugin.openpoker.SessionStatus;
import com.aprey.jira.plugin.openpoker.persistence.PersistenceService;
import com.atlassian.jira.issue.Issue;
import com.atlassian.jira.plugin.webfragment.model.JiraHelper;
import com.atlassian.jira.security.xsrf.XsrfTokenGenerator;
import com.atlassian.jira.user.ApplicationUser;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.velocity.VelocityContext;
import org.apache.velocity.app.VelocityEngine;
import org.junit.Test;

import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.*;

public class PlanningPokerWebPanelProviderTest {
    @Test
    public void showsStopButtonOnlyToModerator() throws Exception {
        PersistenceService persistence = mock(PersistenceService.class);
        UserConverter converter = mock(UserConverter.class);
        XsrfTokenGenerator tokens = mock(XsrfTokenGenerator.class);
        ApplicationUser currentUser = mock(ApplicationUser.class);
        ApplicationUser moderator = mock(ApplicationUser.class);
        JiraHelper helper = mock(JiraHelper.class);
        HttpServletRequest request = mock(HttpServletRequest.class);
        Issue issue = mock(Issue.class);
        when(helper.getContextParams()).thenReturn(Map.of("issue", issue));
        when(helper.getRequest()).thenReturn(request);
        when(issue.getKey()).thenReturn("TEST-1");
        when(moderator.getId()).thenReturn(7L);
        when(currentUser.getId()).thenReturn(7L, 8L);
        PokerSession session = PokerSession.builder()
                .moderator(moderator)
                .status(SessionStatus.IN_PROGRESS)
                .estimationUnit(EstimationUnit.CLASSIC_PLANNING)
                .estimationGrades(List.of())
                .estimates(List.of())
                .build();
        when(persistence.getActiveSession("TEST-1")).thenReturn(Optional.of(session));
        when(persistence.getFinaleEstimate("TEST-1")).thenReturn(Optional.empty());

        PlanningPokerWebPanelProvider provider = new PlanningPokerWebPanelProvider(persistence, converter, tokens);
        assertTrue(renderPanel(provider.getContextMap(currentUser, helper)).contains("value=\"Stop Estimation\""));
        assertFalse(renderPanel(provider.getContextMap(currentUser, helper)).contains("value=\"Stop Estimation\""));
    }

    private String renderPanel(Map<String, Object> context) throws Exception {
        String template;
        try (var input = getClass().getResourceAsStream("/templates/planning-poker.vm")) {
            assertNotNull(input);
            template = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        VelocityEngine engine = new VelocityEngine();
        engine.setProperty("parser.pool.class", "org.apache.velocity.runtime.ParserPoolImpl");
        engine.setProperty("runtime.log.logsystem.class", "org.apache.velocity.runtime.log.NullLogChute");
        engine.init();
        StringWriter output = new StringWriter();
        engine.evaluate(new VelocityContext(context), output, "planning-poker-test", template);
        return output.toString();
    }

    @Test
    public void providesTokenForTheCurrentBrowserRequest() {
        PersistenceService persistence = mock(PersistenceService.class);
        UserConverter converter = mock(UserConverter.class);
        XsrfTokenGenerator tokens = mock(XsrfTokenGenerator.class);
        ApplicationUser user = mock(ApplicationUser.class);
        JiraHelper helper = mock(JiraHelper.class);
        HttpServletRequest request = mock(HttpServletRequest.class);
        Issue issue = mock(Issue.class);
        when(helper.getContextParams()).thenReturn(Map.of("issue", issue));
        when(helper.getRequest()).thenReturn(request);
        when(issue.getKey()).thenReturn("TEST-1");
        when(user.getId()).thenReturn(7L);
        when(persistence.getActiveSession("TEST-1")).thenReturn(Optional.empty());
        when(persistence.getLatestCompletedSession("TEST-1")).thenReturn(Optional.empty());
        when(persistence.getFinaleEstimate("TEST-1")).thenReturn(Optional.empty());
        when(tokens.generateToken(request)).thenReturn("session-token");

        Map<String, Object> context = new PlanningPokerWebPanelProvider(persistence, converter, tokens)
                .getContextMap(user, helper);

        assertEquals("session-token", context.get("pokerXsrfToken"));
        verify(tokens).generateToken(request);
    }
}
