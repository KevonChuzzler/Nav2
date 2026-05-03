package com.navipark.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.auth.api.signin.*;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.*;

public class LoginActivity extends AppCompatActivity {

    private static final int RC_GOOGLE = 9001;
    private FirebaseAuth mAuth;
    private GoogleSignInClient mGoogleClient;
    private String mode = "login";
    private ProgressBar progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        mAuth = FirebaseAuth.getInstance();
        mode  = getIntent().getStringExtra("mode");
        if (mode == null) mode = "login";

        // Google Sign-In config
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
        mGoogleClient = GoogleSignIn.getClient(this, gso);

        TextView tvTitle      = findViewById(R.id.tvLoginTitle);
        EditText etEmail      = findViewById(R.id.etEmail);
        EditText etPassword   = findViewById(R.id.etPassword);
        CheckBox cbRememberMe = findViewById(R.id.cbRememberMe);
        Button   btnPrimary   = findViewById(R.id.btnLogin);
        Button   btnGoogle    = findViewById(R.id.btnGoogleLogin);
        TextView tvForgot     = findViewById(R.id.tvForgotPassword);
        Button   btnSwitch    = findViewById(R.id.btnRegister);
        progressBar           = findViewById(R.id.progressBar);

        if ("register".equals(mode)) {
            tvTitle.setText("Create Account");
            btnPrimary.setText("Create Account");
            btnSwitch.setText("Already have an account? Sign In");
            tvForgot.setVisibility(View.GONE);
        }

        btnPrimary.setOnClickListener(v -> {
            String email = etEmail.getText().toString().trim();
            String pass  = etPassword.getText().toString();
            if (TextUtils.isEmpty(email)) { toast("Enter your email"); return; }
            if (pass.length() < 6)        { toast("Password must be at least 6 characters"); return; }

            showLoading(true);
            if ("register".equals(mode)) {
                mAuth.createUserWithEmailAndPassword(email, pass)
                    .addOnSuccessListener(r -> {
                        showLoading(false);
                        startActivity(new Intent(this, OnboardingProfileActivity.class));
                        finish();
                    })
                    .addOnFailureListener(e -> { showLoading(false); toast(e.getMessage()); });
            } else {
                mAuth.signInWithEmailAndPassword(email, pass)
                    .addOnSuccessListener(r -> {
                        showLoading(false);
                        startActivity(new Intent(this, HomeActivity.class));
                        finish();
                    })
                    .addOnFailureListener(e -> { showLoading(false); toast("Incorrect email or password."); });
            }
        });

        btnGoogle.setOnClickListener(v -> {
            showLoading(true);
            startActivityForResult(mGoogleClient.getSignInIntent(), RC_GOOGLE);
        });

        tvForgot.setOnClickListener(v -> {
            String email = etEmail.getText().toString().trim();
            if (TextUtils.isEmpty(email)) { toast("Enter your email first"); return; }
            mAuth.sendPasswordResetEmail(email)
                .addOnSuccessListener(r -> toast("Reset email sent! Check your inbox."))
                .addOnFailureListener(e -> toast(e.getMessage()));
        });

        btnSwitch.setOnClickListener(v -> {
            Intent i = new Intent(this, LoginActivity.class);
            i.putExtra("mode", "login".equals(mode) ? "register" : "login");
            startActivity(i); finish();
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == RC_GOOGLE) {
            try {
                GoogleSignInAccount account = GoogleSignIn.getSignedInAccountFromIntent(data)
                        .getResult(ApiException.class);
                firebaseAuthWithGoogle(account.getIdToken());
            } catch (ApiException e) {
                showLoading(false);
                toast("Google Sign-In failed: " + e.getMessage());
            }
        }
    }

    private void firebaseAuthWithGoogle(String idToken) {
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        mAuth.signInWithCredential(credential)
            .addOnSuccessListener(result -> {
                showLoading(false);
                boolean isNew = result.getAdditionalUserInfo() != null
                        && result.getAdditionalUserInfo().isNewUser();
                if (isNew) {
                    startActivity(new Intent(this, OnboardingProfileActivity.class));
                } else {
                    startActivity(new Intent(this, HomeActivity.class));
                }
                finish();
            })
            .addOnFailureListener(e -> { showLoading(false); toast(e.getMessage()); });
    }

    private void showLoading(boolean show) {
        progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void toast(String msg) { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show(); }
}
