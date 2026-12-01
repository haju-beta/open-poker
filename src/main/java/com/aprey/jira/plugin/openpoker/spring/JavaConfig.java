package com.aprey.jira.plugin.openpoker.spring;

import com.aprey.jira.plugin.openpoker.IssueServiceFacade;
import com.aprey.jira.plugin.openpoker.api.ApplyVoteProcessor;
import com.aprey.jira.plugin.openpoker.api.RequestAccess;
import com.aprey.jira.plugin.openpoker.api.UserConverter;
import com.aprey.jira.plugin.openpoker.persistence.EntityToObjConverter;
import com.aprey.jira.plugin.openpoker.persistence.EstimationDeckService;
import com.aprey.jira.plugin.openpoker.persistence.PersistenceService;
import com.aprey.jira.plugin.openpoker.persistence.QueryBuilderService;
import com.atlassian.activeobjects.external.ActiveObjects;
import com.atlassian.jira.avatar.AvatarService;
import com.atlassian.jira.bc.issue.IssueService;
import com.atlassian.jira.issue.CustomFieldManager;
import com.atlassian.jira.issue.IssueManager;
import com.atlassian.jira.security.JiraAuthenticationContext;
import com.atlassian.jira.security.xsrf.XsrfTokenGenerator;
import com.atlassian.jira.user.util.UserManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static com.atlassian.plugins.osgi.javaconfig.OsgiServices.importOsgiService;

@Configuration
public class JavaConfig {
    @Bean
    public ActiveObjects activeObjects() {
        return importOsgiService(ActiveObjects.class);
    }

    @Bean
    public AvatarService avatarService() {
        return importOsgiService(AvatarService.class);
    }

    @Bean
    public CustomFieldManager customFieldManager() {
        return importOsgiService(CustomFieldManager.class);
    }

    @Bean
    public IssueManager issueManager() {
        return importOsgiService(IssueManager.class);
    }

    @Bean
    public IssueService issueService() {
        return importOsgiService(IssueService.class);
    }

    @Bean
    public JiraAuthenticationContext authenticationContext() {
        return importOsgiService(JiraAuthenticationContext.class);
    }

    @Bean
    public XsrfTokenGenerator xsrfTokenGenerator() {
        return importOsgiService(XsrfTokenGenerator.class);
    }

    @Bean
    public UserManager userManager() {
        return importOsgiService(UserManager.class);
    }

    /*  */

    @Bean
    public ApplyVoteProcessor applyVoteProcessor() {
        return new ApplyVoteProcessor();
    }

    @Bean
    public RequestAccess requestAccess(JiraAuthenticationContext authenticationContext, IssueService issueService) {
        return new RequestAccess(authenticationContext, issueService);
    }

    @Bean
    public EstimationDeckService estimationDeckService() {
        return new EstimationDeckService();
    }

    @Bean
    public EntityToObjConverter entityToObjConverter(UserManager userManager, EstimationDeckService estimationDeckService) {
        return new EntityToObjConverter(userManager, estimationDeckService);
    }

    @Bean
    public IssueServiceFacade issueServiceFacade(CustomFieldManager customFieldManager, IssueService issueService, IssueManager issueManager) {
        return new IssueServiceFacade(customFieldManager, issueService, issueManager);
    }

    @Bean
    public PersistenceService persistenceService(ActiveObjects activeObjects, EntityToObjConverter entityToObjConverter, QueryBuilderService queryBuilderService, IssueServiceFacade issueServiceFacade, EstimationDeckService estimationDeckService) {
        return new PersistenceService(activeObjects, entityToObjConverter, queryBuilderService, issueServiceFacade, estimationDeckService);
    }

    @Bean
    public QueryBuilderService queryBuilderService() {
        return new QueryBuilderService();
    }

    @Bean
    public UserConverter userConverter(AvatarService avatarService) {
        return new UserConverter(avatarService);
    }
}
