<?php

namespace App\Console\Commands;

use App\Enums\Role;
use App\Models\User;
use App\Services\OneTimeCodes;
use Illuminate\Console\Command;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Validator;

/**
 * Creates an administrator, or makes an existing account one and sets its
 * password. Administrators sign in to the portal with this password plus a
 * code emailed to them, so the address must be one they can read.
 */
class CreateAdmin extends Command
{
    protected $signature = 'patulod:admin
        {email : The administrator\'s email address}
        {--name= : Their name}
        {--password= : Skip the prompt (avoid on shared machines: it lands in shell history)}';

    protected $description = 'Create a Komyuter administrator';

    public function handle(): int
    {
        $email = OneTimeCodes::normalize($this->argument('email'));
        $password = $this->option('password') ?? $this->secret('Password (12 characters or more)');
        $name = $this->option('name') ?? $this->ask('Name', User::where('email', $email)->value('name') ?? 'Administrator');

        $validator = Validator::make(compact('email', 'password', 'name'), [
            'email' => ['required', 'email:rfc'],
            'password' => ['required', 'string', 'min:12'],
            'name' => ['required', 'string', 'max:100'],
        ]);
        if ($validator->fails()) {
            foreach ($validator->errors()->all() as $error) {
                $this->error($error);
            }

            return self::FAILURE;
        }

        $user = DB::transaction(function () use ($email, $password, $name) {
            $user = User::firstOrNew(['email' => $email]);
            $user->forceFill([
                'name' => $name,
                'password' => $password,
                'email_verified_at' => $user->email_verified_at ?? now(),
            ])->save();
            $user->grantRole(Role::Customer);
            $user->grantRole(Role::Admin);

            return $user;
        });

        $this->info("{$user->email} is an administrator. Sign-in codes will be emailed to that address.");

        return self::SUCCESS;
    }
}
