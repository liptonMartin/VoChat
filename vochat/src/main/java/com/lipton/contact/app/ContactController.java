package com.lipton.contact.app;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/contact")
@RequiredArgsConstructor
public class ContactController {
    private final ContactHandle contactHandle;

    @PostMapping("/create")
    public ResponseEntity<ContactDto>

}