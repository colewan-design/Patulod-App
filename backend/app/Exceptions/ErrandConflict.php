<?php

namespace App\Exceptions;

use RuntimeException;

/**
 * An errand or offer asked to move somewhere its current state doesn't
 * allow: accepting a second offer, a step out of order, an offer on a closed
 * errand. Rendered as 409 with the message written for the person.
 */
class ErrandConflict extends RuntimeException {}
