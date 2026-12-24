package com.remoterecruit.pages;

import utils.Env;

public class LoginPageJobseeker {
	public static class LoginModule {
		public static final String loginusername = Env.get("JOBSEEKER_EMAIL", "imran+js@remoterecruit.com");
		public static final String loginpassword = Env.get("JOBSEEKER_PASSWORD", "Test123456");
		public static final String loginwrongusername = "wrong_user";
		public static final String signinBTN = "/html[1]/body[1]/div[1]/div[2]/main[1]/nav[1]/div[1]/div[2]/button[1]";
		public static final String user_name = "//input[@id='email']";
		public static final String continurBtn = "/html[1]/body[1]/div[1]/div[2]/div[3]/div[1]/div[1]/div[1]/div[1]/form[1]/div[3]/button[1]";
		public static final String signinwithpasswordBtn = "/html[1]/body[1]/div[1]/div[2]/div[3]/div[1]/div[1]/div[1]/div[1]/div[1]/form[1]/div[2]/div[1]/div[2]/div[1]";
		public static final String password = "/html[1]/body[1]/div[1]/div[2]/div[3]/div[1]/div[1]/div[1]/div[1]/div[1]/form[1]/div[2]/div[1]/div[2]/div[2]/div[1]/div[1]/div[1]/input[1]";
		public static final String nextBtn = "/html[1]/body[1]/div[1]/div[2]/div[3]/div[1]/div[1]/div[1]/div[1]/div[1]/form[1]/div[3]/button[1]";

	}
}
