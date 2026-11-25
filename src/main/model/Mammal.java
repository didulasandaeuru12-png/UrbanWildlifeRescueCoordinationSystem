package main.model;

public class Mammal extends Animal {
    public Mammal(String animalId, String species, int age, AnimalCondition condition) {
        super(animalId, species, age, condition);
    }

    @Override
    public String getAnimalType() {
        return "Mammal";
    }
}
