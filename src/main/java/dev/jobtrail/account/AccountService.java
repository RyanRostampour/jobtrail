package dev.jobtrail.account;

import dev.jobtrail.application.JobApplicationRepository;
import dev.jobtrail.resume.ResumeRepository;
import dev.jobtrail.user.AppUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Removes a user and everything they own, so a tester can take their data back without help. */
@Service
public class AccountService {

    private final AppUserRepository users;
    private final JobApplicationRepository applications;
    private final ResumeRepository resumes;

    public AccountService(AppUserRepository users, JobApplicationRepository applications, ResumeRepository resumes) {
        this.users = users;
        this.applications = applications;
        this.resumes = resumes;
    }

    /** Deletes the user's applications (with stored postings and scores), résumé and account. Idempotent. */
    @Transactional
    public void delete(Long userId) {
        applications.deleteByOwnerId(userId);
        resumes.deleteByOwnerId(userId);
        users.deleteById(userId); // no-op when the account is already gone
    }
}
