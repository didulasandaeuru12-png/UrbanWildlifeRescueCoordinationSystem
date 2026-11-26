# Urban Wildlife Rescue Coordination System

## Run the console application

From the project directory, compile and start the application:

```powershell
mvn compile
java -cp target\classes main.Main
```

The application displays the incident and rescue-team menu. Enter a menu
number from 1 to 11 and follow the prompts. Invalid selections are reported
without closing the application.

If `data\teams.csv` and `data\incidents.csv` exist, the application loads their
records at startup. New incidents, assignments, and status changes are saved
through `FileManager`; rescue teams registered from the menu are available for
the current application session.

## Run the tests

```powershell
mvn test
```