<?php

namespace App\Exceptions;

use RuntimeException;

/** A rider application asked to move somewhere its current status doesn't allow. Rendered as 409. */
class RiderStatusConflict extends RuntimeException {}
