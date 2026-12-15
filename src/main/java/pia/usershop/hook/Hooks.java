package pia.usershop.hook;

import org.bukkit.Bukkit;
import org.bukkit.plugin.RegisteredServiceProvider;

/** 등록된 연결 지점을 찾는다. 부를 때마다 찾으므로 다른 플러그인이 나중에 켜져도 된다. */
public final class Hooks {

    private final BuiltinWallet builtinWallet;

    public Hooks(BuiltinWallet builtinWallet) {
        this.builtinWallet = builtinWallet;
    }

    public StallHook stalls() {
        RegisteredServiceProvider<StallHook> rsp = Bukkit.getServicesManager().getRegistration(StallHook.class);
        return rsp == null ? StallHook.DEFAULT : rsp.getProvider();
    }

    public WalletHook wallet() {
        RegisteredServiceProvider<WalletHook> rsp = Bukkit.getServicesManager().getRegistration(WalletHook.class);
        return rsp == null ? builtinWallet : rsp.getProvider();
    }

    /** 내장 테스트 지갑을 쓰는 중인지 (관리자 돈 지급 명령어는 이때만 동작). */
    public boolean usingBuiltinWallet() {
        return wallet() == builtinWallet;
    }

    public BuiltinWallet builtinWallet() {
        return builtinWallet;
    }
}
