package dev.jobtrail.resume;

import dev.jobtrail.common.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@Transactional
public class ResumeService {

    private final ResumeRepository repository;

    public ResumeService(ResumeRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public ResumeResponse get(Long ownerId) {
        return ResumeResponse.from(find(ownerId).orElseThrow(() -> new NotFoundException("No resume saved")));
    }

    @Transactional(readOnly = true)
    public Optional<String> content(Long ownerId) {
        return find(ownerId).map(Resume::getContent);
    }

    /** Creates the user's resume or replaces the existing one. */
    public ResumeResponse save(Long ownerId, String content) {
        Resume resume = find(ownerId).orElseGet(() -> new Resume(ownerId, content));
        resume.setContent(content);
        return ResumeResponse.from(repository.saveAndFlush(resume));
    }

    public void delete(Long ownerId) {
        repository.deleteByOwnerId(ownerId);
    }

    private Optional<Resume> find(Long ownerId) {
        return repository.findByOwnerId(ownerId);
    }
}
