package com.julesmeister.tipid.ingredient;

import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import java.util.List;

@Controller
public class IngredientController {

    @QueryMapping
    public List<Ingredient> ingredients() {
        return List.of(
                new Ingredient("1", "Chicken thigh"),
                new Ingredient("2", "Rice"),
                new Ingredient("3", "Soy sauce"),
                new Ingredient("4", "Garlic"),
                new Ingredient("5", "Red onion")
        );
    }
}