package com.marketplace.user.beans;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.ArrayList;
import java.util.List;

@Singleton
@Startup //initialization
public class CategorySingletonBean {

    private List<String> categories = new ArrayList<>();

    @PostConstruct //call method after instantiating the bean
    public void init() {
        categories.add("Plumbing");
        categories.add("Carpentry");
        categories.add("Electrical");
        categories.add("Cleaning");
        categories.add("Painting");
    }

    public List<String> getAll() {
        return categories;
    }

    public void addCategory(String category) {
        if (!categories.contains(category)) {
            categories.add(category);
        }
    }


}
