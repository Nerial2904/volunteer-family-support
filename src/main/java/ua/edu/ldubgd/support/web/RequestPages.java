package ua.edu.ldubgd.support.web;

import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ua.edu.ldubgd.support.domain.RequestStatus;
import ua.edu.ldubgd.support.domain.Role;
import ua.edu.ldubgd.support.dto.CatalogDtos.Input;
import ua.edu.ldubgd.support.dto.RequestDtos.*;
import ua.edu.ldubgd.support.service.AccountService;
import ua.edu.ldubgd.support.service.CatalogService;
import ua.edu.ldubgd.support.service.RequestService;
import ua.edu.ldubgd.support.service.SupportException;

@Controller
public class RequestPages {
    private final AccountService accounts;
    private final RequestService requests;
    private final CatalogService catalog;
    private final boolean showApiDocs;

    public RequestPages(AccountService accounts, RequestService requests, CatalogService catalog,
                        @Value("${springdoc.swagger-ui.enabled:true}") boolean showApiDocs) {
        this.accounts = accounts;
        this.requests = requests;
        this.catalog = catalog;
        this.showApiDocs = showApiDocs;
    }

    @ModelAttribute("viewer")
    Viewer viewer(Principal principal) {
        if (principal == null) {
            return null;
        }
        var account = accounts.activeAccount(principal.getName());
        return new Viewer(account.getDisplayName(), account.getRole());
    }

    @GetMapping("/")
    String home() {
        return "home";
    }

    @GetMapping("/login")
    String login(Principal principal) {
        return principal == null ? "login" : "redirect:/dashboard";
    }

    @GetMapping("/dashboard")
    String dashboard(Principal principal, Model model) {
        model.addAttribute("overview", requests.dashboard(principal.getName()));
        model.addAttribute("showApiDocs", showApiDocs);
        return "dashboard";
    }

    @GetMapping("/requests")
    String list(@RequestParam(defaultValue = "") String q,
                @RequestParam(required = false) RequestStatus status,
                @RequestParam(defaultValue = "0") int page, Principal principal, Model model) {
        model.addAttribute("results", requests.list(principal.getName(), status, q, page));
        model.addAttribute("statuses", RequestStatus.values());
        model.addAttribute("selectedStatus", status);
        model.addAttribute("q", q);
        return "requests/list";
    }

    @GetMapping("/requests/new")
    String newRequest(Model model) {
        model.addAttribute("form", new Create("", "", null, 1));
        model.addAttribute("catalog", catalog.list());
        return "requests/new";
    }

    @PostMapping("/requests/new")
    String create(@Valid @ModelAttribute("form") Create form, BindingResult binding, Principal principal,
                  Model model, RedirectAttributes flash) {
        if (!binding.hasErrors()) {
            try {
                long id = requests.create(principal.getName(), form);
                flash.addFlashAttribute("notice", "Заявку подано на перевірку.");
                return "redirect:/requests/" + id;
            } catch (SupportException failure) {
                binding.reject("request", failure.getMessage());
            }
        }
        model.addAttribute("catalog", catalog.list());
        return "requests/new";
    }

    @GetMapping("/requests/{id}")
    String detail(@PathVariable long id, Principal principal, Model model) {
        Detail request = requests.get(principal.getName(), id);
        model.addAttribute("request", request);
        if (request.actions().edit()) {
            model.addAttribute("catalog", catalog.list());
        }
        return "requests/detail";
    }

    @GetMapping("/requests/{id}/edit")
    String edit(@PathVariable long id, Principal principal, Model model) {
        Detail request = requests.get(principal.getName(), id);
        if (!request.actions().edit()) {
            throw new AccessDeniedException("Редагування цієї заявки недоступне.");
        }
        model.addAttribute("form", new Edit(request.title(), request.description()));
        model.addAttribute("id", id);
        return "requests/edit";
    }

    @PostMapping("/requests/{id}/edit")
    String update(@PathVariable long id, @Valid @ModelAttribute("form") Edit form, BindingResult binding,
                  Principal principal, Model model, RedirectAttributes flash) {
        if (binding.hasErrors()) {
            model.addAttribute("id", id);
            return "requests/edit";
        }
        requests.update(principal.getName(), id, form);
        flash.addFlashAttribute("notice", "Зміни збережено.");
        return "redirect:/requests/" + id;
    }

    @PostMapping("/requests/{id}/delete")
    String delete(@PathVariable long id, Principal principal, RedirectAttributes flash) {
        requests.delete(principal.getName(), id);
        flash.addFlashAttribute("notice", "Заявку відкликано.");
        return "redirect:/requests";
    }

    @PostMapping("/requests/{id}/items")
    String addItem(@PathVariable long id, @Valid @ModelAttribute ItemInput item, BindingResult binding,
                   Principal principal, RedirectAttributes flash) {
        if (binding.hasErrors()) {
            flash.addFlashAttribute("warning", "Оберіть позицію та вкажіть кількість від 1 до 100.");
        } else {
            try {
                requests.addItem(principal.getName(), id, item);
                flash.addFlashAttribute("notice", "Позицію додано.");
            } catch (SupportException failure) {
                flash.addFlashAttribute("warning", failure.getMessage());
            }
        }
        return "redirect:/requests/" + id;
    }

    @PostMapping("/requests/{id}/items/{positionId}/remove")
    String removeItem(@PathVariable long id, @PathVariable long positionId, Principal principal,
                      RedirectAttributes flash) {
        try {
            requests.deleteItem(principal.getName(), id, positionId);
            flash.addFlashAttribute("notice", "Позицію вилучено.");
        } catch (SupportException failure) {
            flash.addFlashAttribute("warning", failure.getMessage());
        }
        return "redirect:/requests/" + id;
    }

    @PostMapping("/requests/{id}/review")
    String review(@PathVariable long id, @Valid @ModelAttribute Review review, BindingResult binding,
                  Principal principal, RedirectAttributes flash) {
        if (binding.hasErrors()) {
            flash.addFlashAttribute("warning", "Вкажіть рішення. Коментар може містити до 300 символів.");
        } else {
            try {
                requests.review(principal.getName(), id, review);
                flash.addFlashAttribute("notice", "Рішення збережено.");
            } catch (SupportException failure) {
                flash.addFlashAttribute("warning", failure.getMessage());
            }
        }
        return "redirect:/requests/" + id;
    }

    @PostMapping("/requests/{id}/claim")
    String claim(@PathVariable long id, Principal principal, RedirectAttributes flash) {
        requests.claim(principal.getName(), id);
        flash.addFlashAttribute("notice", "Ви взяли заявку в роботу.");
        return "redirect:/requests/" + id;
    }

    @PostMapping("/requests/{id}/complete")
    String complete(@PathVariable long id, Principal principal, RedirectAttributes flash) {
        requests.complete(principal.getName(), id);
        flash.addFlashAttribute("notice", "Заявку виконано.");
        return "redirect:/requests/" + id;
    }

    @GetMapping("/catalog")
    String catalog(Model model) {
        model.addAttribute("items", catalog.list());
        return "catalog/list";
    }

    @GetMapping("/catalog/new")
    String newSupply(Model model) {
        model.addAttribute("form", new Input(null, "", ""));
        return supplyForm(model);
    }

    @PostMapping("/catalog/new")
    String createSupply(@Valid @ModelAttribute("form") Input form, BindingResult binding, Principal principal,
                        Model model, RedirectAttributes flash) {
        if (!binding.hasErrors()) {
            try {
                catalog.create(principal.getName(), form);
                flash.addFlashAttribute("notice", "Позицію додано до каталогу.");
                return "redirect:/catalog";
            } catch (SupportException failure) {
                binding.reject("catalog", failure.getMessage());
            }
        }
        return supplyForm(model);
    }

    @GetMapping("/catalog/{id}/edit")
    String editSupply(@PathVariable long id, Model model) {
        var item = catalog.get(id);
        model.addAttribute("id", id);
        model.addAttribute("form", new Input(item.category().id(), item.name(), item.unit()));
        return supplyForm(model);
    }

    @PostMapping("/catalog/{id}/edit")
    String updateSupply(@PathVariable long id, @Valid @ModelAttribute("form") Input form, BindingResult binding,
                        Principal principal, Model model, RedirectAttributes flash) {
        if (!binding.hasErrors()) {
            try {
                catalog.update(principal.getName(), id, form);
                flash.addFlashAttribute("notice", "Позицію оновлено.");
                return "redirect:/catalog";
            } catch (SupportException failure) {
                binding.reject("catalog", failure.getMessage());
            }
        }
        model.addAttribute("id", id);
        return supplyForm(model);
    }

    @PostMapping("/catalog/{id}/delete")
    String deleteSupply(@PathVariable long id, Principal principal, RedirectAttributes flash) {
        try {
            catalog.delete(principal.getName(), id);
            flash.addFlashAttribute("notice", "Позицію вилучено.");
        } catch (SupportException failure) {
            flash.addFlashAttribute("warning", failure.getMessage());
        }
        return "redirect:/catalog";
    }

    @ExceptionHandler(SupportException.class)
    ModelAndView showError(SupportException failure) {
        ModelAndView view = new ModelAndView("error");
        view.setStatus(failure.getStatus());
        view.addObject("status", failure.getStatus().value());
        view.addObject("detail", failure.getMessage());
        return view;
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ModelAndView showDataConflict() {
        ModelAndView view = new ModelAndView("error");
        view.setStatus(HttpStatus.CONFLICT);
        view.addObject("status", HttpStatus.CONFLICT.value());
        view.addObject("detail", "Зміна конфліктує з наявними даними. Оновіть сторінку й спробуйте ще раз.");
        return view;
    }

    private String supplyForm(Model model) {
        model.addAttribute("categories", catalog.categories());
        return "catalog/form";
    }

    public record Viewer(String name, Role role) {}
}
