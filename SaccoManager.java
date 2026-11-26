import java.io.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// custom exception for overdrafts
class InsufficientFundsException extends Exception {
    public InsufficientFundsException(String message) {
        super(message);
    }
}

interface Auditable {
    void logTransaction(String message);
}

abstract class Account implements Auditable {
    private String accountNumber;
    private double balance;
    private ArrayList<String> transactionHistory;

    public Account(String accountNumber, double initialBalance) {
        this.accountNumber = accountNumber;
        this.balance = initialBalance;
        this.transactionHistory = new ArrayList<>();
    }

    public String getAccountNumber() { return accountNumber; }
    public double getBalance() { return balance; }
    public ArrayList<String> getTransactionHistory() { return transactionHistory; }

    public void deposit(double amount) {
        if (amount > 0) {
            balance += amount;
            String log = "Deposited KSh " + amount + " | New Balance: KSh " + balance;
            transactionHistory.add(log);
            logTransaction(log);
        } else {
            System.out.println("Error: Deposit amount must be positive.");
        }
    }

    public void withdraw(double amount) throws InsufficientFundsException {
        if (amount <= 0) {
            System.out.println("Error: Withdrawal amount must be positive.");
            return;
        }
        if (amount > balance) {
            throw new InsufficientFundsException("Insufficient funds! Balance is: KSh " + balance);
        }
        balance -= amount;
        String log = "Withdrew KSh " + amount + " | New Balance: KSh " + balance;
        transactionHistory.add(log);
        logTransaction(log);
    }

    public abstract double calculateInterest();

    @Override
    public void logTransaction(String message) {
        try (FileWriter fw = new FileWriter("transactions.txt", true);
             PrintWriter pw = new PrintWriter(fw)) {
            
            // added timestamps
            LocalDateTime now = LocalDateTime.now();
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            
            pw.println("[" + now.format(formatter) + "] Acc: " + accountNumber + " | " + message);
        } catch (IOException e) {
            System.out.println("Error writing to log: " + e.getMessage());
        }
    }
}

class SavingsAccount extends Account {
    public SavingsAccount(String accountNumber, double initialBalance) {
        super(accountNumber, initialBalance);
    }

    @Override
    public double calculateInterest() {
        return getBalance() * 0.05; 
    }
}

class LoanAccount extends Account {
    public LoanAccount(String accountNumber, double initialBalance) {
        super(accountNumber, initialBalance);
    }

    @Override
    public double calculateInterest() {
        return getBalance() * 0.12; 
    }
}

class Member {
    private String memberId;
    private String name;
    private String nationalId;
    private Map<String, Account> accounts;

    public Member(String memberId, String name, String nationalId) {
        this.memberId = memberId;
        this.name = name;
        this.nationalId = nationalId;
        this.accounts = new HashMap<>();
    }

    public String getMemberId() { return memberId; }
    public String getName() { return name; }
    public String getNationalId() { return nationalId; }
    public Map<String, Account> getAccounts() { return accounts; }

    public void addAccount(String type, Account account) {
        accounts.put(type, account);
    }
}

public class SaccoManager {
    private static HashMap<String, Member> membersDb = new HashMap<>();
    private static HashSet<String> registeredNationalIds = new HashSet<>();
    private static final String MEMBERS_FILE = "members.csv";

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        loadData();
        
        int choice = 0;
        do {
            System.out.println("\n=== M-KOPO SACCO ===");
            System.out.println("1. Register Member");
            System.out.println("2. Open Account");
            System.out.println("3. Deposit");
            System.out.println("4. Withdraw");
            System.out.println("5. View Details");
            System.out.println("6. Exit");
            
            choice = getIntInput(scanner, "Choice: ");

            switch (choice) {
                case 1: registerMember(scanner); break;
                case 2: openAccount(scanner); break;
                case 3: depositMoney(scanner); break;
                case 4: withdrawMoney(scanner); break;
                case 5: viewMemberDetails(scanner); break;
                case 6: 
                    saveData();
                    System.out.println("Data saved. Goodbye!");
                    break;
                default: System.out.println("Invalid choice.");
            }
        } while (choice != 6);
        
        scanner.close();
    }

    // helper to stop the program crashing if user types letters
    private static int getIntInput(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                int value = scanner.nextInt();
                scanner.nextLine(); 
                return value;
            } catch (InputMismatchException e) {
                System.out.println("Please enter a number.");
                scanner.nextLine(); 
            }
        }
    }

    private static double getDoubleInput(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                double value = scanner.nextDouble();
                scanner.nextLine(); 
                return value;
            } catch (InputMismatchException e) {
                System.out.println("Please enter a valid amount.");
                scanner.nextLine();
            }
        }
    }

    private static void registerMember(Scanner scanner) {
        System.out.print("Enter Member ID: ");
        String id = scanner.nextLine();
        
        if (membersDb.containsKey(id)) {
            System.out.println("ID already exists.");
            return;
        }

        System.out.print("Enter Name: ");
        String name = scanner.nextLine();
        
        System.out.print("Enter National ID: ");
        String nationalId = scanner.nextLine();

        if (registeredNationalIds.contains(nationalId)) {
            System.out.println("National ID already registered.");
            return;
        }

        Member newMember = new Member(id, name, nationalId);
        membersDb.put(id, newMember);
        registeredNationalIds.add(nationalId);
        
        try (PrintWriter pw = new PrintWriter(new FileWriter("transactions.txt", true))) {
            LocalDateTime now = LocalDateTime.now();
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            pw.println("[" + now.format(formatter) + "] NEW MEMBER: " + name + " (ID: " + id + ")");
        } catch (IOException e) {
            System.out.println("Could not write to log.");
        }
        
        System.out.println("Member registered!");
    }

    private static void openAccount(Scanner scanner) {
        System.out.print("Enter Member ID: ");
        String id = scanner.nextLine();
        
        Member member = membersDb.get(id);
        if (member == null) {
            System.out.println("Member not found.");
            return;
        }

        System.out.println("1. Savings");
        System.out.println("2. Loan");
        int type = getIntInput(scanner, "Type: ");

        String accountNumber = id + "-" + System.currentTimeMillis() % 10000;
        String typeName = (type == 1) ? "Savings" : (type == 2) ? "Loan" : "";

        if (typeName.isEmpty()) {
            System.out.println("Invalid type.");
            return;
        }

        // stop user from overwriting an existing account
        if (member.getAccounts().containsKey(typeName)) {
            System.out.println("Member already has a " + typeName + " account.");
            return;
        }

        if (type == 1) {
            member.addAccount(typeName, new SavingsAccount(accountNumber, 0));
        } else {
            member.addAccount(typeName, new LoanAccount(accountNumber, 0));
        }
        
        System.out.println(typeName + " Account opened: " + accountNumber);
    }

    private static void depositMoney(Scanner scanner) {
        Account account = findAccount(scanner);
        if (account == null) return;

        double amount = getDoubleInput(scanner, "Amount to deposit: ");
        account.deposit(amount);
        System.out.println("New Balance: KSh " + account.getBalance());
    }

    private static void withdrawMoney(Scanner scanner) {
        Account account = findAccount(scanner);
        if (account == null) return;

        double amount = getDoubleInput(scanner, "Amount to withdraw: ");
        
        try {
            account.withdraw(amount);
            System.out.println("New Balance: KSh " + account.getBalance());
        } catch (InsufficientFundsException e) {
            System.out.println("FAILED: " + e.getMessage());
        }
    }

    private static void viewMemberDetails(Scanner scanner) {
        System.out.print("Enter Member ID: ");
        String id = scanner.nextLine();
        Member member = membersDb.get(id);

        if (member == null) {
            System.out.println("Member not found.");
            return;
        }

        System.out.println("\n--- DETAILS ---");
        System.out.println("Name: " + member.getName());
        System.out.println("ID: " + member.getMemberId());
        System.out.println("National ID: " + member.getNationalId());

        Map<String, Account> accounts = member.getAccounts();
        if (accounts.isEmpty()) {
            System.out.println("No accounts.");
        } else {
            for (Map.Entry<String, Account> entry : accounts.entrySet()) {
                Account acc = entry.getValue();
                System.out.println("---");
                System.out.println(entry.getKey() + " No: " + acc.getAccountNumber());
                System.out.println("Balance: KSh " + acc.getBalance());
                // polymorphism in action here
                System.out.println("Interest: KSh " + acc.calculateInterest());
            }
        }
    }

    private static Account findAccount(Scanner scanner) {
        System.out.print("Enter Member ID: ");
        String id = scanner.nextLine();
        Member member = membersDb.get(id);

        if (member == null) {
            System.out.println("Member not found.");
            return null;
        }

        System.out.print("Account type (Savings/Loan): ");
        String type = scanner.nextLine().trim();

        // fix casing so "savings" works too
        String formattedType = type.substring(0, 1).toUpperCase() + type.substring(1).toLowerCase();
        
        Account account = member.getAccounts().get(formattedType);
        if (account == null) {
            System.out.println("Account not found.");
            return null;
        }
        return account;
    }

    private static void loadData() {
        File file = new File(MEMBERS_FILE);
        if (!file.exists()) {
            return;
        }

        try (Scanner fileScanner = new Scanner(file)) {
            while (fileScanner.hasNextLine()) {
                String line = fileScanner.nextLine();
                String[] parts = line.split(",");

                if (parts.length == 6) {
                    try {
                        String memberId = parts[0];
                        String name = parts[1];
                        String nationalId = parts[2];
                        String accType = parts[3];
                        String accNumber = parts[4];
                        double balance = Double.parseDouble(parts[5]);

                        Member member = membersDb.getOrDefault(memberId, new Member(memberId, name, nationalId));
                        membersDb.put(memberId, member);
                        registeredNationalIds.add(nationalId);

                        // check if they actually have an account
                        if (!accType.equals("NO_ACCOUNT")) {
                            Account account = accType.equals("Savings") ? 
                                new SavingsAccount(accNumber, balance) : 
                                new LoanAccount(accNumber, balance);
                            member.addAccount(accType, account);
                        }
                    } catch (NumberFormatException e) {
                        System.out.println("Skipping bad data line.");
                    }
                }
            }
        } catch (FileNotFoundException e) {
            System.out.println("Error loading: " + e.getMessage());
        }
    }

    private static void saveData() {
        try (PrintWriter pw = new PrintWriter(new FileWriter(MEMBERS_FILE))) {
            for (Member member : membersDb.values()) {
                
                // make sure we don't lose members who haven't opened an account yet
                if (member.getAccounts().isEmpty()) {
                    pw.println(member.getMemberId() + "," + member.getName() + "," + 
                               member.getNationalId() + ",NO_ACCOUNT,NONE,0.0");
                    continue;
                }

                for (Map.Entry<String, Account> entry : member.getAccounts().entrySet()) {
                    String accType = entry.getKey();
                    Account acc = entry.getValue();

                    pw.println(member.getMemberId() + "," + member.getName() + "," + 
                               member.getNationalId() + "," + accType + "," + 
                               acc.getAccountNumber() + "," + acc.getBalance());
                }
            }
        } catch (IOException e) {
            System.out.println("Error saving: " + e.getMessage());
        }
    }
}