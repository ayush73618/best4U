package com.best4u.backend.config;

import com.best4u.backend.category.entity.Category;
import com.best4u.backend.category.repository.CategoryRepository;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

// Seeds the starter categories on first run, so sellers have somewhere to
// list products and the shop has category filters. No products are seeded:
// the catalog is whatever sellers add. Only runs once - it checks whether
// any category already exists, so it never overwrites or duplicates real
// data on subsequent restarts.
@Component
public class CatalogDataSeeder implements CommandLineRunner {

    private final CategoryRepository categoryRepository;

    public CatalogDataSeeder(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Override
    public void run(String... args) {
        if (categoryRepository.count() > 0) {
            return;
        }

        saveCategory("Electronics");
        saveCategory("Home");
        saveCategory("Clothing");
        saveCategory("Grocery");
    }

    private void saveCategory(String name) {
        Category category = new Category();
        category.setName(name);
        category.setSlug(name.toLowerCase());
        categoryRepository.save(category);
    }
}
