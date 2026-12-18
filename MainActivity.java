package com.aruljayam.meterauto.admin;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.widget.*;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class MainActivity extends Activity {

    private FirebaseAuth auth;
    private LinearLayout root;

    private static final String ADMIN_UID = "SET_VERIFIED_ADMIN_UID";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        auth = FirebaseAuth.getInstance();

        FirebaseUser user = auth.getCurrentUser();

        if (isAdmin(user)) {
            showDashboard();
        } else {
            if (user != null) auth.signOut();
            showLogin();
        }
    }

    private boolean isAdmin(FirebaseUser user) {
        return user != null
            && ADMIN_UID.equals(user.getUid());
    }

    private void showLogin() {
        baseScreen("ARUL JAYAM ADMIN LOGIN");

        EditText email = new EditText(this);
        email.setHint("Admin Email");
        email.setInputType(
            InputType.TYPE_CLASS_TEXT |
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        );

        EditText password = new EditText(this);
        password.setHint("Password");
        password.setInputType(
            InputType.TYPE_CLASS_TEXT |
            InputType.TYPE_TEXT_VARIATION_PASSWORD
        );

        Button login = new Button(this);
        login.setText("LOGIN");

        TextView status = new TextView(this);

        root.addView(email);
        root.addView(password);
        root.addView(login);
        root.addView(status);
        login.setOnClickListener(v -> loginAdmin(email, password, login, status));
    }

    private void loginAdmin(
        EditText email,
        EditText password,
        Button login,
        TextView status
    ) {
        String e = email.getText().toString().trim();
        String p = password.getText().toString();

        if (e.isEmpty() || p.isEmpty()) {
            status.setText("Enter Email and Password");
            return;
        }

        login.setEnabled(false);
        status.setText("Checking Admin Login...");

        auth.signInWithEmailAndPassword(e, p)
            .addOnCompleteListener(this, task -> {
                login.setEnabled(true);

                if (!task.isSuccessful()) {
                    status.setText("LOGIN FAILED");
                    return;
                }

                FirebaseUser user = auth.getCurrentUser();

                if (!isAdmin(user)) {
                    auth.signOut();
                    status.setText("ADMIN ACCESS DENIED");
                    return;
                }

                showDashboard();
            });
    }

    private void showDashboard() {
        FirebaseUser user = auth.getCurrentUser();

        if (!isAdmin(user)) {
            auth.signOut();
            showLogin();
            return;
        }

        baseScreen("ARUL JAYAM ADMIN DASHBOARD");

        TextView welcome = new TextView(this);
        welcome.setText("Admin Login Successful");
        welcome.setTextSize(18);

        Button logout = new Button(this);
        logout.setText("LOGOUT");

        root.addView(welcome);
        root.addView(logout);

        logout.setOnClickListener(v -> {
            auth.signOut();
            showLogin();
        });
    }

    private void baseScreen(String title) {
        ScrollView scroll = new ScrollView(this);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 40, 32, 32);

        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextSize(24);

        root.addView(heading);
        scroll.addView(root);
        setContentView(scroll);
    }
}
