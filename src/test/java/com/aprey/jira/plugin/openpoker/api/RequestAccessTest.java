package com.aprey.jira.plugin.openpoker.api;

import com.atlassian.jira.bc.issue.IssueService;
import com.atlassian.jira.issue.MutableIssue;
import com.atlassian.jira.security.JiraAuthenticationContext;
import com.atlassian.jira.user.ApplicationUser;
import org.junit.Test;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class RequestAccessTest {
    private final JiraAuthenticationContext authentication = mock(JiraAuthenticationContext.class);
    private final IssueService issueService = mock(IssueService.class);
    private final ApplicationUser user = mock(ApplicationUser.class);
    private final IssueService.IssueResult result = mock(IssueService.IssueResult.class);
    private final RequestAccess access = new RequestAccess(authentication, issueService);

    @Test
    public void retrievesOnlyIssuesVisibleToAuthenticatedUser() {
        MutableIssue issue = mock(MutableIssue.class);
        when(authentication.getLoggedInUser()).thenReturn(user);
        when(issueService.getIssue(user, "TEST-1")).thenReturn(result);
        when(result.isValid()).thenReturn(true);
        when(result.getIssue()).thenReturn(issue);

        assertSame(user, access.currentUser());
        assertSame(issue, access.visibleIssue(user, "TEST-1").orElseThrow());
        verify(issueService).getIssue(user, "TEST-1");
    }

    @Test
    public void hidesInaccessibleAndMissingIssues() {
        when(issueService.getIssue(user, "TEST-1")).thenReturn(result);
        when(result.isValid()).thenReturn(false);
        assertTrue(access.visibleIssue(user, "TEST-1").isEmpty());

        when(result.isValid()).thenReturn(true);
        assertTrue(access.visibleIssue(user, "TEST-1").isEmpty());
        assertTrue(access.visibleIssue(user, null).isEmpty());
    }
}
