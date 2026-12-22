package com.example.fishertech;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class LoginActivity extends AppCompatActivity {

    private EditText email, password;
    private Button loginBtn;
    private TextView tvSignUp, tvForgotPassword;
    private ImageView togglePassword;
    private FirebaseAuth mAuth;
    private DatabaseReference mDatabase;
    private boolean isPasswordVisible = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppTheme.applySavedTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        mAuth = FirebaseAuth.getInstance();
        mDatabase = FirebaseDatabase.getInstance().getReference();

        email = findViewById(R.id.email);
        password = findViewById(R.id.password);
        loginBtn = findViewById(R.id.loginBtn);
        tvSignUp = findViewById(R.id.tvSignUp);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        togglePassword = findViewById(R.id.togglePassword);

        loginBtn.setOnClickListener(v -> loginUser());
        tvSignUp.setOnClickListener(v -> startActivity(new Intent(this, RegisterActivity.class)));
        tvForgotPassword.setOnClickListener(v -> resetPassword());

        togglePassword.setOnClickListener(v -> {
            if (isPasswordVisible) {
                password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                togglePassword.setImageResource(android.R.drawable.ic_menu_view);
                isPasswordVisible = false;
            } else {
                password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
                togglePassword.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
                isPasswordVisible = true;
            }
            password.setSelection(password.getText().length());
        });
    }

    private void loginUser() {
        String userEmail = email.getText().toString().trim();
        String userPass = password.getText().toString().trim();

        if (TextUtils.isEmpty(userEmail) || TextUtils.isEmpty(userPass)) {
            Toast.makeText(this, "Punan ang lahat ng detalye", Toast.LENGTH_SHORT).show();
            return;
        }

        loginBtn.setEnabled(false);
        mAuth.signInWithEmailAndPassword(userEmail, userPass)
                .addOnCompleteListener(task -> {
                    loginBtn.setEnabled(true);
                    if (task.isSuccessful()) {
                        AppTheme.applySavedTheme(this);
                        AppTheme.rememberCurrentUserMode(
                                getSharedPreferences(AppTheme.PREFS_NAME, MODE_PRIVATE));
                        checkUserRole();
                    } else {
                        Toast.makeText(this, "Mali ang account details.", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void checkUserRole() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {

            mDatabase.child("FisherTech").child("Users").child(user.getUid())
                    .child("last_login").setValue(System.currentTimeMillis());

            // ADMIN QUICK CHECK
            if ("admin@fishertech.com".equals(user.getEmail())) {
                startActivity(new Intent(LoginActivity.this, DashboardAdminActivity.class));
                finish();
                return;
            }

            // CHECK IF USER RECORD EXISTS IN DATABASE
            mDatabase.child("FisherTech").child("Users").child(user.getUid())
                    .addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(@NonNull DataSnapshot snapshot) {
                            if (snapshot.exists()) {
                                Boolean isDisabled = snapshot.child("disable").getValue(Boolean.class);
                                if (isDisabled != null && isDisabled) {
                                    mAuth.signOut();
                                    Toast.makeText(LoginActivity.this, "Naka-disable ang iyong account.", Toast.LENGTH_LONG).show();
                                } else {
                                    startActivity(new Intent(LoginActivity.this, DashboardActivity.class));
                                    finish();
                                }
                            } else {
                                mAuth.signOut();
                                Toast.makeText(LoginActivity.this, "Tinanggal ng Admin ang rekord ng iyong account.", Toast.LENGTH_LONG).show();
                            }
                        }

                        @Override
                        public void onCancelled(@NonNull DatabaseError error) {
                            Toast.makeText(LoginActivity.this, "Hindi ma-verify ang account ngayon.", Toast.LENGTH_SHORT).show();
                        }
                    });
        }
    }

    private void resetPassword() {
        String userEmail = email.getText().toString().trim();

        if (TextUtils.isEmpty(userEmail)) {
            email.setError("Ilagay muna ang iyong email address");
            email.requestFocus();
            Toast.makeText(this, "Ilagay ang email address upang makatanggap ng reset link.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(userEmail).matches()) {
            email.setError("Ilagay ang wastong email address");
            email.requestFocus();
            return;
        }

        tvForgotPassword.setEnabled(false);
        mAuth.sendPasswordResetEmail(userEmail)
                .addOnCompleteListener(task -> {
                    tvForgotPassword.setEnabled(true);
                    if (task.isSuccessful()) {
                        Toast.makeText(
                                LoginActivity.this,
                                "Naipadala na ang password reset link sa " + userEmail + ". I-check ang Inbox o Spam.",
                                Toast.LENGTH_LONG
                        ).show();
                    } else {
                        String errorMsg = (task.getException() != null && task.getException().getMessage() != null)
                                ? task.getException().getMessage()
                                : "Hindi naipadala ang reset link.";
                        Toast.makeText(
                                LoginActivity.this,
                                "Nabigo ang pagpapadala: " + errorMsg,
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }
}