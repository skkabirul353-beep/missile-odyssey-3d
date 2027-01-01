package com.pdfmaster.docs.ui

import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.PdfMasterException

data class UserMessage(val title: String, val body: String)

/** Every error a user can see, in plain language. */
object Errors {
    fun describe(e: Throwable): UserMessage = when (e) {
        is PdfMasterException -> describe(e.code, e.detail)
        is OutOfMemoryError -> describe(ErrorCode.OUT_OF_MEMORY, null)
        else -> describe(ErrorCode.PROCESSING_FAILED, null)
    }

    fun describe(code: String?, detail: String?): UserMessage =
        describe(ErrorCode.entries.firstOrNull { it.name == code } ?: ErrorCode.PROCESSING_FAILED, detail)

    fun describe(code: ErrorCode, detail: String?): UserMessage = when (code) {
        ErrorCode.UNSUPPORTED_FORMAT -> UserMessage("This file can’t be used", detail ?: "It is not a PDF document.")
        ErrorCode.CORRUPTED -> UserMessage("This file is damaged", "The document can’t be read. Try getting a new copy of it.")
        ErrorCode.EMPTY_FILE -> UserMessage("This file is empty", "It contains no pages.")
        ErrorCode.PASSWORD_REQUIRED -> UserMessage("Password required", "This document is protected. Enter its password to open it.")
        ErrorCode.WRONG_PASSWORD -> UserMessage("Wrong password", "That password doesn’t open this document. Check capital letters and try again.")
        ErrorCode.ACCESS_DENIED -> UserMessage("No access to this file", "Android no longer allows access to it, or its storage isn’t available. Choose the file again.")
        ErrorCode.SOURCE_MISSING -> UserMessage("File not found", "It was moved, renamed or deleted. Choose the file again.")
        ErrorCode.PERMISSION_RESTRICTED -> UserMessage("Not allowed by the author", "The author of this document doesn’t permit this action. Enter the owner password to continue.")
        ErrorCode.LOW_STORAGE -> UserMessage("Not enough storage", "Free some space on this device and try again. Your original file is unchanged.")
        ErrorCode.OUT_OF_MEMORY -> UserMessage("Not enough memory", "This device ran out of memory. Close other apps, or use fewer pages or a lower quality.")
        ErrorCode.IMAGE_FAILED -> UserMessage("Picture can’t be read", detail?.let { "“$it” is damaged or has an unsupported format." } ?: "It is damaged or has an unsupported format.")
        ErrorCode.UNSUPPORTED_FEATURE -> UserMessage("Not supported", detail ?: "This document uses a feature PDF Master doesn’t support.")
        ErrorCode.OCR_LANGUAGE_MISSING -> UserMessage("Language not available", detail?.let { "No text recognition data is installed for $it." } ?: "Choose at least one language.")
        ErrorCode.OCR_FAILED -> UserMessage("Text recognition failed", "The recognition engine couldn’t start. Try again with one language.")
        ErrorCode.VALIDATION_FAILED -> UserMessage("The result didn’t pass its check", "The new file wasn’t valid, so it was discarded. Your original file is unchanged.")
        ErrorCode.INVALID_SETTINGS -> UserMessage("Check your settings", detail ?: "These settings don’t work together.")
        ErrorCode.SECRET_EXPIRED -> UserMessage("Enter the password again", "Passwords are never stored, so this step has to be repeated after the app was closed.")
        ErrorCode.INTERRUPTED -> UserMessage("Stopped too often", "This job was interrupted several times. Try fewer pages or a lower quality.")
        ErrorCode.PROCESSING_FAILED -> UserMessage("Something went wrong", "The document couldn’t be processed. Your original file is unchanged.")
    }
}
