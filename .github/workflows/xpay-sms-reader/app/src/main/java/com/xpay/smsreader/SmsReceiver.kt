package com.xpay.smsreader

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.util.regex.Pattern

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        val db = FirebaseFirestore.getInstance()

        for (sms in messages) {
            val sender = sms.displayOriginatingAddress?.trim() ?: continue
            val body = sms.messageBody?.trim() ?: continue

            val allowedSenders = listOf("bKash", "NAGAD", "16216", "upay", "Rocket")
            if (allowedSenders.none { sender.contains(it, ignoreCase = true) }) continue

            val amount = extractAmount(body)
            val trxId = extractTrxId(body)
            val customerPhone = extractPhone(body)

            val payload = hashMapOf(
                "sender" to sender,
                "body" to body,
                "amount" to amount,
                "trxId" to trxId,
                "customerPhone" to customerPhone,
                "status" to "UNMATCHED",
                "receivedAt" to FieldValue.serverTimestamp()
            )

            db.collection("sms_logs")
                .add(payload)
                .addOnSuccessListener { docRef ->
                    Log.d("SmsReceiver", "Saved SMS log: ${docRef.id}")
                    tryMatchOrder(db, docRef.id, amount, trxId, customerPhone)
                }
                .addOnFailureListener { e ->
                    Log.e("SmsReceiver", "Firestore error", e)
                }
        }
    }

    private fun extractAmount(body: String): String {
        val pattern = Pattern.compile("(?:Tk|BDT|৳)\s*([0-9,]+(?:\.[0-9]{1,2})?)", Pattern.CASE_INSENSITIVE)
        val matcher = pattern.matcher(body)
        return if (matcher.find()) matcher.group(1)?.replace(",", "") ?: "" else ""
    }

    private fun extractTrxId(body: String): String {
        val pattern = Pattern.compile("(?:TrxID|TxnId|TxID)[:\s]*([A-Z0-9]{6,15})", Pattern.CASE_INSENSITIVE)
        val matcher = pattern.matcher(body)
        return if (matcher.find()) matcher.group(1)?.uppercase() ?: "" else ""
    }

    private fun extractPhone(body: String): String {
        val pattern = Pattern.compile("(01[3-9][0-9]{8})")
        val matcher = pattern.matcher(body)
        return if (matcher.find()) matcher.group(1) ?: "" else ""
    }

    private fun tryMatchOrder(
        db: FirebaseFirestore,
        smsDocId: String,
        amount: String,
        trxId: String,
        customerPhone: String
    ) {
        if (amount.isEmpty()) return

        db.collection("orders")
            .whereEqualTo("status", "PENDING")
            .get()
            .addOnSuccessListener { snapshot ->
                for (doc in snapshot.documents) {
                    val orderAmount = (doc.get("amount")?.toString() ?: "").replace(",", "").trim()
                    val orderPhone = (doc.get("customerPhone")?.toString() ?: "").trim()

                    val amountMatches = orderAmount.isNotEmpty() && orderAmount == amount
                    val phoneMatches = customerPhone.isEmpty() || orderPhone.endsWith(customerPhone.takeLast(10))

                    if (amountMatches && phoneMatches) {
                        val updates = hashMapOf<String, Any>(
                            "status" to "SUCCESS",
                            "matchedSmsId" to smsDocId,
                            "trxId" to trxId,
                            "verifiedAt" to FieldValue.serverTimestamp()
                        )
                        doc.reference.update(updates)
                        db.collection("sms_logs").document(smsDocId)
                            .update(
                                mapOf(
                                    "status" to "MATCHED",
                                    "matchedOrderDocId" to doc.id
                                )
                            )
                        break
                    }
                }
            }
    }
}
