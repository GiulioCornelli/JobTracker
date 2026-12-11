package jobtracker.document.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jobtracker.document.dto.ObjectInfoResponse;
import jobtracker.document.service.StorageService;
import jobtracker.document.validation.ValidKey;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/objects")
@RequiredArgsConstructor
public class ObjectController {

    private final StorageService storageService;

    @GetMapping("/{key}")
    public ObjectInfoResponse info(@PathVariable @ValidKey String key) {
        return storageService.head(key);
    }
}
