package uk.ac.tees.mad.sharequick.plaform.util

import java.io.InputStream

object StreamHolder {
    var pendingInputStream: InputStream? = null
}