# Urban Wildlife Rescue Coordination System

## Run the console application

Requires JDK 25. Maven compilation targets Java 25.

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
through `FileManager`. Rescue teams registered from the menu are saved to
`data\teams.csv` and remain available after restart. Team workload is persisted
when incidents are assigned or completed/rejected.

## Run the tests

```powershell
mvn test
```