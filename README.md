# 💬 Multi-User Chat Application (Java)

## 📌 Project Overview

The Multi-User Chat Application is a Java-based real-time communication system built using core Java, socket programming, and multithreading.  
The system follows a client–server architecture that allows multiple users to communicate simultaneously over a network.

The application demonstrates strong Object-Oriented Programming (OOP) principles and modular system design.

---

## 🚀 Key Features

- Real-time multi-user communication  
- Client–Server architecture  
- Thread-per-client concurrency model  
- Channel-based messaging  
- Private messaging support  
- Organized message routing  
- Graceful client connection and disconnection handling  
- Scalable and modular OOP-based design  

---

## 🏗️ System Architecture

The project is structured into multiple layers:

### 🔹 Communication Layer
- Client  
- ClientHandler (extends Thread)  
- Socket management  

### 🔹 Core Domain Layer
- User  
- Message (Abstract Class)  
- TextMessage  
- SystemMessage  
- Channel  

### 🔹 Service Layer
- ChatService (Interface)  
- MessageService (Interface)  
- ChannelService (Interface)  
- ChatServer  
- MessageDispatcher  
- ChannelManager  

---

## 🧠 OOP Concepts Implemented

- **Encapsulation** – Private data members with controlled access  
- **Abstraction** – Interfaces to define service contracts  
- **Inheritance** – Message hierarchy and Thread extension  
- **Polymorphism** – Dynamic message processing  
- **Composition** – Object collaboration between Server, Channel, and User  
- **SOLID Principles** – Modular and maintainable design  

---

## 🛠️ Technologies Used

- Java (Core Java)  
- Socket Programming  
- Multithreading  
- Java Collections Framework  

---

## 👥 Team Contribution

- Networking & Concurrency  
- Core OOP Design  
- Service Layer & Architecture  
- Integration, Testing & Documentation  

---

## 🎯 Project Objective

To design and implement a scalable, real-time communication system using Java while applying strong object-oriented design principles and concurrent programming techniques.

---

## 🔮 Future Enhancements

- GUI-based client interface  
- Database integration for message persistence  
- Role-based access control  
- Encryption for secure communication  
- Web-based version using Java frameworks  

---