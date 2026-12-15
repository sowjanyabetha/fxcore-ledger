package com.fxcore.ledger_transfer_service.util;

import com.fxcore.ledger_transfer_service.dtos.TransferRequest;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class RequestHashUtil {

    private RequestHashUtil() {

    }

    public static String generateHash(TransferRequest request){

        BigDecimal fxRate = request.fxRate() == null
                ? BigDecimal.ONE
                : request.fxRate();

        String requestData = String.join("|",
                request.fromAccountId().toString(),
                request.toAccountId().toString(),
                request.sourceAmount().toString(),
                request.sourceCurrency(),
                request.targetCurrency(),
                fxRate.stripTrailingZeros().toPlainString());

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(
                    requestData.getBytes(StandardCharsets.UTF_8)
            );
            return HexFormat.of().formatHex(hash);
        }catch (NoSuchAlgorithmException e){
            throw new IllegalStateException(
                    "Unable to generate request hash", e
            );

        }

    }
}
