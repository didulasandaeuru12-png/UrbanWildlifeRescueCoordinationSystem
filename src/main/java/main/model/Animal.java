package main.model;

import java.util.Objects;

public abstract class Animal {
    private String animalId;
    private String species;
    private int age;
    private AnimalCondition condition;

    protected Animal(String animalId, String species, int age, AnimalCondition condition) {
        setAnimalId(animalId);
        setSpecies(species);
        setAge(age);
        setCondition(condition);
    }

    public abstract String getAnimalType();

    // Updates add animal type.
    public static Animal addAnimalType(
            String animalType,
            String animalId,
            String species,
            int age,
            AnimalCondition condition
    ) {
        if (animalType == null) {
            throw new IllegalArgumentException("Animal type cannot be null.");
        }
        switch (animalType.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "bird":
                return new Bird(animalId, species, age, condition);
            case "mammal":
                return new Mammal(animalId, species, age, condition);
            case "reptile":
                return new Reptile(animalId, species, age, condition);
            default:
                throw new IllegalArgumentException(
                        "Unsupported animal type: " + animalType);
        }
    }

    public synchronized AnimalCondition getAnimalCondition() {
        return condition;
    }

    // Handles validate animal.
    public synchronized boolean validateAnimal() {
        return animalId != null && !animalId.trim().isEmpty()
                && species != null && !species.trim().isEmpty()
                && age >= 0
                && condition != null;
    }

    public synchronized void updateCondition(AnimalCondition newCondition) {
        setCondition(newCondition);
    }

    public synchronized void updateCondition(String newCondition) {
        setCondition(AnimalCondition.fromString(newCondition));
    }

    // Returns get details.
    public synchronized String getDetails() {
        return "Animal ID: " + animalId
                + ", Type: " + getAnimalType()
                + ", Species: " + species
                + ", Age: " + age
                + ", Condition: " + condition;
    }

    public synchronized String getAnimalId() {
        return animalId;
    }

    public synchronized void setAnimalId(String animalId) {
        if (animalId == null || animalId.trim().isEmpty()) {
            throw new IllegalArgumentException("Animal ID cannot be empty.");
        }
        this.animalId = animalId.trim();
    }

    public synchronized String getSpecies() {
        return species;
    }

    public synchronized void setSpecies(String species) {
        if (species == null || species.trim().isEmpty()) {
            throw new IllegalArgumentException("Species cannot be empty.");
        }
        this.species = species.trim();
    }

    public synchronized int getAge() {
        return age;
    }

    public synchronized void setAge(int age) {
        if (age < 0) {
            throw new IllegalArgumentException("Age cannot be negative.");
        }
        this.age = age;
    }

    public synchronized AnimalCondition getCondition() {
        return condition;
    }

    public synchronized void setCondition(AnimalCondition condition) {
        if (condition == null) {
            throw new IllegalArgumentException("Animal condition cannot be null.");
        }
        this.condition = condition;
    }

    @Override
    public synchronized String toString() {
        return getDetails();
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof Animal)) {
            return false;
        }
        Animal other = (Animal) object;
        return Objects.equals(animalId, other.animalId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(animalId);
    }
}
