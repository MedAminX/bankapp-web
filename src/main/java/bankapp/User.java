package bankapp;
import java.io.Serializable;

public abstract class User implements Serializable {
    private static final long serialVersionUID = 6663143963503944431L;
    protected String id;
    protected String password;

    public User(String id, String password) {
        this.id = id;
        this.password = password;
    }

    public String getId() { return id; }

    public boolean login(String password) {
        return this.password.equals(password);
    }

    public abstract void afficherMenu(BankSystem banque, java.util.Scanner sc);
}
