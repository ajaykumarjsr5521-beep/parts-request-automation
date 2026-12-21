package com.partsautomation.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** Approved parts and their standard prices, loaded from catalog.csv. */
@Component
public class Catalog {

    public record CatalogItem(String partNumber, String description, BigDecimal standardPrice, int maxQuantity) {}

    private final Map<String, CatalogItem> items = new HashMap<>();

    public Catalog() throws IOException {
        var resource = new ClassPathResource("catalog.csv");
        try (var reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            reader.readLine(); // header
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] cols = line.split(",");
                var item = new CatalogItem(cols[0].trim(), cols[1].trim(),
                        new BigDecimal(cols[2].trim()), Integer.parseInt(cols[3].trim()));
                items.put(item.partNumber(), item);
            }
        }
    }

    public Optional<CatalogItem> find(String partNumber) {
        return Optional.ofNullable(items.get(partNumber));
    }

    public int size() {
        return items.size();
    }
}
