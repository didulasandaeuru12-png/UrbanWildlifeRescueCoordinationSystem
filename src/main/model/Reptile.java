package main.model;

public class Reptile extends Animal {
    public Reptile(String animalId, String species, int age, AnimalCondition condition) {
        super(animalId, species, age, condition);
    }

    @Override
    public String getAnimalType() {
        return "Reptile";
    }
}
