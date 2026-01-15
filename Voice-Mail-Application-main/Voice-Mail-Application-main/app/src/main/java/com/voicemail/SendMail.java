package com.voicemail;

import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.AsyncTask;
import android.os.Handler;
import android.speech.tts.TextToSpeech;
import android.util.Log;

import java.util.Locale;
import java.util.Properties;

import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;

public class SendMail extends AsyncTask<Void, Void, String> {

    private Context context;
    private Session session;

    private String email;
    private String subject;
    private String message;

    private TextToSpeech tts;
    private ProgressDialog progressDialog;

    public SendMail(Context context, String email, String subject, String message) {
        this.context = context;
        this.email = email;
        this.subject = subject;
        this.message = message;

        tts = new TextToSpeech(context, status -> {
            if (status != TextToSpeech.ERROR) {
                tts.setLanguage(Locale.UK);
            }
        });
    }

    @Override
    protected void onPreExecute() {
        super.onPreExecute();
        progressDialog = ProgressDialog.show(context, "Sending message", "Please wait...", false, false);
    }

    @Override
    protected String doInBackground(Void... params) {
        if (!isNetworkAvailable()) {
            return "NO_INTERNET";
        }

        try {
            Properties props = new Properties();
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.starttls.enable", "true");
            props.put("mail.smtp.host", "smtp.gmail.com");
            props.put("mail.smtp.port", "587");

            session = Session.getInstance(props, new javax.mail.Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(Config.EMAIL, Config.PASSWORD);
                }
            });

            MimeMessage mm = new MimeMessage(session);
            mm.setFrom(new InternetAddress(Config.EMAIL));
            mm.addRecipient(Message.RecipientType.TO, new InternetAddress(email));
            mm.setSubject(subject);
            mm.setText(message);

            Transport.send(mm);
            return "SUCCESS";

        } catch (MessagingException e) {
            Log.e("SendMail", "Failed to send email", e);
            return "FAILED";
        }
    }

    @Override
    protected void onPostExecute(String result) {
        super.onPostExecute(result);
        progressDialog.dismiss();

        switch (result) {
            case "SUCCESS":
                tts.speak("Message Sent", TextToSpeech.QUEUE_FLUSH, null);

                // Exit app after sending
                new Handler().postDelayed(() -> {
                    if (context instanceof MainActivity) {
                        ((MainActivity) context).finishAffinity();
                    }
                }, 3000);
                break;

            case "NO_INTERNET":
                showTapAnywhereRetryDialog();
                break;

            case "FAILED":
            default:
                tts.speak("Failed to send email", TextToSpeech.QUEUE_FLUSH, null);
                break;
        }
    }

    private boolean isNetworkAvailable() {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm != null) {
            NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
            return activeNetwork != null && activeNetwork.isConnected();
        }
        return false;
    }

    private void showTapAnywhereRetryDialog() {
        tts.speak("No Internet Connection. Tap anywhere to retry.", TextToSpeech.QUEUE_FLUSH, null);

        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setCancelable(true);
        builder.setMessage("No Internet Connection. Tap anywhere to retry.");

        AlertDialog dialog = builder.create();
        dialog.show();

        dialog.getWindow().getDecorView().setOnClickListener(v -> {
            dialog.dismiss();
            new SendMail(context, email, subject, message).execute();
        });
    }
}
