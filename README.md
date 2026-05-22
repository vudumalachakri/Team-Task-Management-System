# Team Task Management System - Backend

A Spring Boot Java RESTful API backend for a collaborative Team Task Management Web Application. Users can create/join projects, manage tasks, assign members, and view project metrics via a live dashboard.

## Features & Requirements Implemented

1. **User Authentication**
   - Secure signup with Name, Email, and Password.
   - Secure token-based Login using **JSON Web Tokens (JWT)**.
2. **Project Management**
   - Project creation (creator is automatically assigned the `ADMIN` role).
   - Project Admins can add and remove members with different roles (`ADMIN`, `MEMBER`).
   - Project Members can view projects they are assigned to.
3. **Task Management**
   - Task creation (with Title, Description, Due Date, and Priority).
   - Task assignment to project members.
   - Status updates (`TO_DO`, `IN_PROGRESS`, `DONE`).
4. **Interactive Dashboard**
   - Real-time aggregated statistics:
     - Total tasks.
     - Task counts grouped by status.
     - Task counts grouped by assignee.
     - Overdue tasks (tasks past due date that are not in the `DONE` status).
5. **Role-Based Access Control (RBAC)**
   - **Admin**: Full task and user management privileges within the project.
   - **Member**: Can only view and update the status of tasks specifically assigned to them.

---

## Tech Stack
- **Language**: Java 21
- **Framework**: Spring Boot 3.2.5
- **Database**: MySQL (local & production) / H2 (for unit and integration tests)
- **Security**: Spring Security & JJWT (Json Web Token)
- **Build Tool**: Maven

---

## Project Structure
```text
team-task-manager/
├── src/
│   ├── main/
│   │   ├── java/com/teamtaskmanager/
│   │   │   ├── config/          # JWT Filter, Security & CORS settings
│   │   │   ├── controller/      # API Rest Controllers (Auth, Project, Task, Dashboard)
│   │   │   ├── dto/             # Request/Response payloads
│   │   │   ├── entity/          # JPA Hibernate Entities (User, Project, Task, etc.)
│   │   │   ├── exception/       # Global custom exceptions and handlers
│   │   │   ├── repository/      # Spring Data JPA repositories
│   │   │   └── service/         # Core business logic implementation
│   │   └── resources/
│   │       └── application.properties # Main MySQL database settings
│   └── test/
│       ├── java/com/teamtaskmanager/controller/ # Controller Integration Tests (H2 database)
│       └── resources/
│           └── application-test.properties       # H2 database configurations for tests
├── Dockerfile                  # Multi-stage Docker config for deployment
├── system.properties           # Java version setup for deployment platforms
├── pom.xml                     # Maven project configuration file
├── Team_Task_Manager.postman_collection.json # API Testing collection
└── README.md                   # Setup guide
```

---

## Local Setup & Running

### 1. Prerequisites
- **Java JDK 21** installed.
- **Maven** installed.
- **MySQL Database Server** installed and running.

### 2. Configure Local Database
Update the database credentials in `src/main/resources/application.properties` (or set environment variables):
```properties
spring.datasource.url=jdbc:mysql://localhost:3306/team_task_manager?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC
spring.datasource.username=root
spring.datasource.password=your_mysql_password
```

### 3. Run Integration Tests
Verify the installation by running the test suite using the in-memory H2 database configuration:
```bash
mvn clean test
```

### 4. Start the Application
Run the Spring Boot application locally:
```bash
mvn spring-boot:run
```
The server will start on port `8080` (`http://localhost:8080`).

---

## API Testing with Postman
A pre-configured Postman collection (`Team_Task_Manager.postman_collection.json`) is included in the project root directory.

### Importing & Running:
1. Open **Postman**.
2. Press `Ctrl + O` (or `Cmd + O` on Mac) or click **File** > **Import...**.
3. Select `Team_Task_Manager.postman_collection.json` from the project root.
4. You will see a folder named **"Team Task Manager API"** in your Postman Collections.
5. Execute the endpoints in order:
   - **Signup Admin**: Registers `admin@test.com`.
   - **Signup Member**: Registers `member@test.com`.
   - **Login Admin**: Logs in as the admin and automatically saves the authentication token.
   - **Create Project**: Creates a project (saves project ID).
   - **Add Member**: Adds the member user to the project.
   - **Create Task**: Creates a task.
   - **Assign Task**: Assigns the task to the member.
   - **Login Member**: Logs in as the member to obtain their token.
   - **Update Task Status**: Modifies the task status as a Member.
   - **Get Project Dashboard**: Views aggregated metrics of the project.

---

## Deployment to Railway

This project is configured to deploy directly to [Railway](https://railway.app/).

### Step 1: Create a MySQL Database on Railway
1. Go to your Railway dashboard and create a new project.
2. Click **+ New** > **Database** > **Add MySQL**.
3. Railway will spin up a MySQL service. Take note of the **Variables** provided by Railway (specifically Host, Port, Database name, User, and Password).

### Step 2: Configure Environment Variables
On your Spring Boot service inside Railway, set the following environment variables:
- `DB_HOST`: The Host address of your Railway MySQL service.
- `DB_PORT`: `3306` (or the port specified by Railway).
- `DB_NAME`: The Database name.
- `DB_USER`: The Database username.
- `DB_PASSWORD`: The Database password.
- `JWT_SECRET`: A secure 256-bit string to sign JWT tokens.

### Step 3: Deploy
1. Initialize a git repository in the project folder and push it to GitHub:
   ```bash
   git init
   git add .
   git commit -m "Initial commit"
   # Push to your GitHub repository
   ```
2. On Railway, click **+ New** > **GitHub Repo** and connect your repository.
3. Railway will detect the `Dockerfile` in the root folder and automatically build the image using JDK 21, compile the code, and launch the web server.
