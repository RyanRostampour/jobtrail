package dev.jobtrail.application;

import dev.jobtrail.common.NotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ApplicationService {

    private final JobApplicationRepository repository;

    public ApplicationService(JobApplicationRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Page<ApplicationResponse> list(Long ownerId, Status status, Pageable pageable) {
        Page<JobApplication> page = status == null
                ? repository.findByOwnerId(ownerId, pageable)
                : repository.findByOwnerIdAndStatus(ownerId, status, pageable);
        return page.map(ApplicationResponse::from);
    }

    @Transactional(readOnly = true)
    public ApplicationResponse get(Long ownerId, Long id) {
        return ApplicationResponse.from(find(ownerId, id));
    }

    public ApplicationResponse create(Long ownerId, ApplicationRequest req) {
        JobApplication a = new JobApplication();
        a.setOwnerId(ownerId);
        apply(a, req);
        return ApplicationResponse.from(repository.save(a));
    }

    public ApplicationResponse update(Long ownerId, Long id, ApplicationRequest req) {
        JobApplication a = find(ownerId, id);
        apply(a, req);
        // Run @PreUpdate before copying the timestamp into the response.
        repository.flush();
        return ApplicationResponse.from(a);
    }

    public void delete(Long ownerId, Long id) {
        repository.delete(find(ownerId, id));
    }

    /** Another user's application is reported as not found, so ids can't be probed. */
    private JobApplication find(Long ownerId, Long id) {
        return repository.findByIdAndOwnerId(id, ownerId).orElseThrow(() -> new NotFoundException("Application " + id + " not found"));
    }

    private void apply(JobApplication a, ApplicationRequest req) {
        a.setCompany(req.company());
        a.setTitle(req.title());
        a.setLocation(req.location());
        a.setUrl(req.url());
        a.setNotes(req.notes());
        if (req.status() != null) a.setStatus(req.status());
        a.setAppliedOn(req.appliedOn());
    }
}
