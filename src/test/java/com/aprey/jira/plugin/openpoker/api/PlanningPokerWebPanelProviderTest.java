package com.aprey.jira.plugin.openpoker.api;

import com.aprey.jira.plugin.openpoker.persistence.PersistenceService;
import com.atlassian.jira.issue.Issue;
import com.atlassian.jira.plugin.webfragment.model.JiraHelper;
import com.atlassian.jira.security.xsrf.XsrfTokenGenerator;
import com.atlassian.jira.user.ApplicationUser;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.*;

public class PlanningPokerWebPanelProviderTest {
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
