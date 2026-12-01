package com.aprey.jira.plugin.openpoker.api;

import com.aprey.jira.plugin.openpoker.EstimationUnit;
import com.aprey.jira.plugin.openpoker.PokerRequestException;
import com.aprey.jira.plugin.openpoker.persistence.PersistenceService;
import com.atlassian.jira.issue.Issue;
import com.atlassian.jira.security.xsrf.XsrfTokenGenerator;
import com.atlassian.jira.user.ApplicationUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.util.Optional;

import static org.mockito.Mockito.*;

public class PokerSessionServletTest {
    private final PersistenceService persistence = mock(PersistenceService.class);
    private final RequestAccess access = mock(RequestAccess.class);
    private final XsrfTokenGenerator xsrf = mock(XsrfTokenGenerator.class);
    private final HttpServletRequest request = mock(HttpServletRequest.class);
    private final HttpServletResponse response = mock(HttpServletResponse.class);
    private final ApplicationUser user = mock(ApplicationUser.class);
    private final Issue issue = mock(Issue.class);
    private final PokerSessionServlet servlet = new PokerSessionServlet(persistence, new ApplyVoteProcessor(), access, xsrf);

    @Before
    public void setUp() {
        when(access.currentUser()).thenReturn(user);
        when(user.getId()).thenReturn(7L);
        when(request.getParameter("atl_token")).thenReturn("valid");
        when(xsrf.generatedByAuthenticatedUser("valid")).thenReturn(true);
        when(xsrf.validateToken(request, "valid")).thenReturn(true);
        when(request.getParameter("issueId")).thenReturn("OLD-1");
        when(access.visibleIssue(user, "OLD-1")).thenReturn(Optional.of(issue));
        when(issue.getKey()).thenReturn("TEST-1");
        when(request.getContextPath()).thenReturn("/jira");
    }

    @Test
    public void usesAuthenticatedUserAndCanonicalIssue() throws IOException {
        when(request.getParameter("action")).thenReturn("Start Estimation");
        when(request.getParameter("estimationScale")).thenReturn("Fibonacci");

        servlet.doPost(request, response);

        verify(persistence).startSession("TEST-1", 7L, EstimationUnit.FIBONACCI);
        verify(request, never()).getParameter("userId");
        verify(response).sendRedirect("/jira/browse/TEST-1");
    }

    @Test
    public void rejectsAnonymousRequests() throws IOException {
        when(access.currentUser()).thenReturn(null);

        servlet.doPost(request, response);

        verify(response).sendError(HttpServletResponse.SC_UNAUTHORIZED);
        verifyNoInteractions(persistence);
    }

    @Test
    public void rejectsMissingOrInvalidToken() throws IOException {
        when(request.getParameter("atl_token")).thenReturn(null, "anonymous", "invalid");
        when(xsrf.generatedByAuthenticatedUser("invalid")).thenReturn(true);

        servlet.doPost(request, response);
        servlet.doPost(request, response);
        servlet.doPost(request, response);

        verify(response, times(3)).sendError(HttpServletResponse.SC_FORBIDDEN);
        verify(xsrf).validateToken(request, "invalid");
        verifyNoInteractions(persistence);
    }

    @Test
    public void rejectsInaccessibleIssue() throws IOException {
        when(access.visibleIssue(user, "OLD-1")).thenReturn(Optional.empty());

        servlet.doPost(request, response);

        verify(response).sendError(HttpServletResponse.SC_NOT_FOUND);
        verifyNoInteractions(persistence);
    }

    @Test
    public void rejectsStopByNonModerator() throws IOException {
        when(request.getParameter("action")).thenReturn("Stop Estimation");
        doThrow(new PokerRequestException(403, "Only the moderator can stop the session"))
                .when(persistence).stopSession("TEST-1", 7L, Optional.empty());

        servlet.doPost(request, response);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN, "Only the moderator can stop the session");
        verify(response, never()).sendRedirect(anyString());
    }

    @Test
    public void rejectsUnknownAction() throws IOException {
        when(request.getParameter("action")).thenReturn("unknown");

        servlet.doPost(request, response);

        verify(response).sendError(HttpServletResponse.SC_BAD_REQUEST);
        verifyNoInteractions(persistence);
    }
}
