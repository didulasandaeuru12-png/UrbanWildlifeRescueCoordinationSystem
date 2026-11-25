package main.model;

public class Bird extends Animal {
    public Bird(String animalId, String species, int age, AnimalCondition condition) {
        super(animalId, species, age, condition);
    }

    @Override
    public String getAnimalType() {
        return "Bird";
    }
}
