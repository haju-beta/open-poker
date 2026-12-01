package com.aprey.jira.plugin.openpoker.api;

import com.atlassian.jira.bc.issue.IssueService;
import com.atlassian.jira.issue.Issue;
import com.atlassian.jira.security.JiraAuthenticationContext;
import com.atlassian.jira.user.ApplicationUser;

import java.util.Optional;

public class RequestAccess {
    private final JiraAuthenticationContext authenticationContext;
    private final IssueService issueService;

    public RequestAccess(JiraAuthenticationContext authenticationContext, IssueService issueService) {
        this.authenticationContext = authenticationContext;
        this.issueService = issueService;
    }

    public ApplicationUser currentUser() {
        return authenticationContext.getLoggedInUser();
    }

    public Optional<Issue> visibleIssue(ApplicationUser user, String issueKey) {
        if (issueKey == null || issueKey.isBlank()) {
            return Optional.empty();
        }
        IssueService.IssueResult result = issueService.getIssue(user, issueKey);
        return result.isValid() ? Optional.ofNullable(result.getIssue()) : Optional.empty();
    }
}
