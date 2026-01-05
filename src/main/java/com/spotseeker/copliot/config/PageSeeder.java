package com.spotseeker.copliot.config;

import com.spotseeker.copliot.model.Page;
import com.spotseeker.copliot.model.PageKey;
import com.spotseeker.copliot.repository.PageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.Arrays;

@Component
@RequiredArgsConstructor
@Slf4j
public class PageSeeder implements CommandLineRunner {

    private final PageRepository pageRepository;

    @Override
    public void run(String... args) {
        log.info("Seeding page table with PageKey enum values...");

        Arrays.stream(PageKey.values())
                .filter(key -> pageRepository.findByKey(key).isEmpty())
                .map(Page::new)
                .forEach(pageRepository::save);

        log.info("Page seeding completed. Total pages: {}", pageRepository.count());
    }
}