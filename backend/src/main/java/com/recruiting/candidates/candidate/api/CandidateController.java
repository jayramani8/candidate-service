package com.recruiting.candidates.candidate.api;

import com.recruiting.candidates.candidate.dto.CandidateResponse;
import com.recruiting.candidates.candidate.dto.CreateCandidateRequest;
import com.recruiting.candidates.candidate.dto.PageResponse;
import com.recruiting.candidates.candidate.dto.UpdateCandidateRequest;
import com.recruiting.candidates.candidate.service.CandidateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping(CandidateController.BASE_PATH)
@Tag(name = "Candidates", description = "Create, read, update, delete, search and filter candidates")
public class CandidateController {

    public static final String BASE_PATH = "/api/v1/candidates";

    private final CandidateService service;

    public CandidateController(CandidateService service) {
        this.service = service;
    }

    @PostMapping(consumes = "application/json")
    @Operation(summary = "Create a candidate")
    @ApiResponse(responseCode = "201", description = "Created; the Location header points to the new candidate")
    @ApiResponse(responseCode = "400", description = "Invalid input")
    @ApiResponse(responseCode = "409", description = "Email already in use")
    public ResponseEntity<CandidateResponse> create(@Valid @RequestBody CreateCandidateRequest request) {
        CandidateResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a candidate by id")
    @ApiResponse(responseCode = "200", description = "Found")
    @ApiResponse(responseCode = "404", description = "No candidate with this id")
    public CandidateResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @GetMapping
    @Operation(summary = "Search and filter candidates",
            description = "All filters are optional and combined with AND. Results are paged; "
                    + "page size is capped at 100. Sortable fields: createdAt, updatedAt, firstName, "
                    + "lastName, email, yearsOfExperience, status. Default sort: createdAt,desc.")
    @ApiResponse(responseCode = "200", description = "A page of matching candidates")
    @ApiResponse(responseCode = "400", description = "Invalid filter, paging or sort parameter")
    public PageResponse<CandidateResponse> search(
            @Valid @ParameterObject CandidateSearchParams params,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return service.search(params.toCriteria(), SortPolicy.apply(pageable));
    }

    @PutMapping(path = "/{id}", consumes = "application/json")
    @Operation(summary = "Replace a candidate",
            description = "Send the complete candidate including the version you last read. "
                    + "A stale version is rejected with 409 so concurrent edits are never silently lost.")
    @ApiResponse(responseCode = "200", description = "Updated")
    @ApiResponse(responseCode = "400", description = "Invalid input")
    @ApiResponse(responseCode = "404", description = "No candidate with this id")
    @ApiResponse(responseCode = "409", description = "Email already in use, or the version is stale")
    public CandidateResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateCandidateRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}") 
    @Operation(summary = "Delete a candidate")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "404", description = "No candidate with this id")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
