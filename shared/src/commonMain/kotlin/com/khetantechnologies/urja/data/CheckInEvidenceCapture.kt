package com.khetantechnologies.urja.data

import androidx.compose.runtime.Composable

@Composable
expect fun rememberCheckInEvidenceCapture(
    onResult: (Result<CheckInEvidence>) -> Unit,
): () -> Unit
