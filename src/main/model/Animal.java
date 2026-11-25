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

    public boolean validateAnimal() {
        return animalId != null && !animalId.trim().isEmpty()
                && species != null && !species.trim().isEmpty()
                && age >= 0
                && condition != null;
    }

    public void updateCondition(AnimalCondition newCondition) {
        setCondition(newCondition);
    }

    public void updateCondition(String newCondition) {
        if (newCondition == null) {
            throw new IllegalArgumentException("Animal condition cannot be null.");
        }

        try {
            setCondition(AnimalCondition.valueOf(newCondition.trim().toUpperCase()));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Invalid animal condition: " + newCondition,
                    exception
            );
        }
    }

    public String getDetails() {
        return "Animal ID: " + animalId
                + ", Type: " + getAnimalType()
                + ", Species: " + species
                + ", Age: " + age
                + ", Condition: " + condition;
    }

    public String getAnimalId() {
        return animalId;
    }

    public void setAnimalId(String animalId) {
        if (animalId == null || animalId.trim().isEmpty()) {
            throw new IllegalArgumentException("Animal ID cannot be empty.");
        }
        this.animalId = animalId.trim();
    }

    public String getSpecies() {
        return species;
    }

    public void setSpecies(String species) {
        if (species == null || species.trim().isEmpty()) {
            throw new IllegalArgumentException("Species cannot be empty.");
        }
        this.species = species.trim();
    }

    public int getAge() {
        return age;
    }

    public void setAge(int age) {
        if (age < 0) {
            throw new IllegalArgumentException("Age cannot be negative.");
        }
        this.age = age;
    }

    public AnimalCondition getCondition() {
        return condition;
    }

    public void setCondition(AnimalCondition condition) {
        if (condition == null) {
            throw new IllegalArgumentException("Animal condition cannot be null.");
        }
        this.condition = condition;
    }

    @Override
    public String toString() {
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
